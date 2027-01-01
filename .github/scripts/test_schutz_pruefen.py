#!/usr/bin/env python3
"""Schutzprüfung: Wiederholung nur ohne Antwort, falsche Antworten scheitern sofort."""
import base64
import http.server
import os
import subprocess
import threading
import time
import unittest

SKRIPT = os.path.join(os.path.dirname(__file__), "schutz_pruefen.sh")
KENNWORT = "test-kennwort"
ZUGANG = "Basic " + base64.b64encode(f"test:{KENNWORT}".encode()).decode()


class App(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        s = self.server
        s.aufrufe.append(self.path)
        if len(s.aufrufe) <= s.haenger:
            time.sleep(1.5)  # länger als das Zeitlimit im Test
            return
        if len(s.aufrufe) <= s.haenger + s.proxyfehler:
            self.send_response(503)
        elif self.path in s.weiterleitungen:
            code, ort = s.weiterleitungen[self.path]
            self.send_response(code)
            self.send_header("Location", ort)
        elif s.geschuetzt and self.headers.get("Authorization") != ZUGANG:
            self.send_response(401)
        else:
            self.send_response(302 if self.path.startswith("/actuator") else s.startseite)
            if s.noindex:
                self.send_header("X-Robots-Tag", "noindex, nofollow")
        self.end_headers()

    def log_message(self, *args):
        pass


class SchutzTest(unittest.TestCase):

    def setUp(self):
        self.server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), App)
        self.server.aufrufe = []
        self.server.haenger = self.server.proxyfehler = 0
        self.server.geschuetzt = self.server.noindex = True
        self.server.startseite = 200
        self.server.weiterleitungen = {}
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.server.shutdown)

    def pruefe(self, umfang="deploy", modus="vorschau", host="sponsorplatz-live.apps.urinet.ch"):
        env = dict(os.environ, HOST_APP=host, SCHUTZ_BASIS=f"http://127.0.0.1:{self.server.server_port}", SCHUTZ_PAUSE="0",
                   SCHUTZ_ZEITLIMIT="1", SITE_MODE=modus, PREVIEW_USER="test", PREVIEW_PASSWORD=KENNWORT)
        lauf = subprocess.run([SKRIPT, umfang], env=env, capture_output=True, text=True, timeout=60)
        self.assertNotIn(KENNWORT, lauf.stdout + lauf.stderr)
        return lauf

    def weiterleitungen(self, umfang="weiterleitungen", www=(301, "https://sponsorplatz.ch/"),
                        sca=(302, "https://sca.urinet.ch/")):
        self.server.weiterleitungen = {"/www/": www, "/sca": sca}
        basis = f"http://127.0.0.1:{self.server.server_port}"
        env = dict(os.environ, SCHUTZ_BASIS=basis, SCHUTZ_WWW=basis + "/www", SCHUTZ_PAUSE="0", SCHUTZ_ZEITLIMIT="1")
        return subprocess.run([SKRIPT, umfang], env=env, capture_output=True, text=True, timeout=60)

    def test_weiterleitungen(self):
        self.assertEqual(0, self.weiterleitungen().returncode)
        self.assertEqual(["/www/", "/sca"], self.server.aufrufe)

    def test_weiterleitung_fehlt(self):
        self.assertEqual(1, self.weiterleitungen(www=(200, "")).returncode)
        self.assertEqual(1, self.weiterleitungen(sca=(401, "")).returncode)

    def test_weiterleitung_mit_falschem_ziel(self):
        # Ohne Router antwortet die Anwendung selbst mit 302 zur Anmeldung
        self.assertEqual(1, self.weiterleitungen(sca=(302, "/login")).returncode)

    def vorab(self, server="127.0.0.1", www=None):
        basis = f"http://127.0.0.1:{self.server.server_port}"
        env = dict(os.environ, SCHUTZ_BASIS=basis, SCHUTZ_WWW=www or basis, SCHUTZ_SERVER=server,
                   SCHUTZ_PAUSE="0", SCHUTZ_ZEITLIMIT="1")
        return subprocess.run([SKRIPT, "vorab"], env=env, capture_output=True, text=True, timeout=60)

    def test_vorab_auch_bei_abgestuerzter_anwendung(self):
        self.assertEqual(0, self.vorab().returncode)
        self.server.proxyfehler = 99
        self.assertEqual(0, self.vorab().returncode)

    def test_vorab_ohne_antwort_der_vergleichsadresse(self):
        env = dict(os.environ, SCHUTZ_BASIS="http://127.0.0.1:1", SCHUTZ_WWW="http://127.0.0.1:1", SCHUTZ_PAUSE="0",
                   SCHUTZ_VERGLEICH=f"https://127.0.0.1:{self.server.server_port}", SCHUTZ_ZEITLIMIT="1")
        lauf = subprocess.run([SKRIPT, "vorab"], env=env, capture_output=True, text=True, timeout=60)
        self.assertEqual(1, lauf.returncode)
        self.assertIn("Vergleich mit der Domain nicht möglich", lauf.stdout)
        self.assertNotIn("(DNS)", lauf.stdout)

    def test_vorab_ueberbrueckt_aussetzer(self):
        self.server.haenger = 1
        self.assertEqual(0, self.vorab().returncode)

    def test_vorab_anderer_server_oder_keine_antwort(self):
        lauf = self.vorab(server="192.0.2.1")
        self.assertEqual(1, lauf.returncode)
        self.assertIn("zeigt nicht auf den Server der Plattform", lauf.stdout)
        # Klartext-Server hinter https: wie ein fehlendes oder ungültiges Zertifikat
        lauf = self.vorab(www=f"https://127.0.0.1:{self.server.server_port}")
        self.assertEqual(1, lauf.returncode)
        self.assertIn("kein gültiges Zertifikat", lauf.stdout)

    def test_nur_eigene_adressen(self):
        for host in ("", "sponsorplatz.example.ch", "www.sponsorplatz.ch", "sponsorplatz.ch.example.ch"):
            env = {k: v for k, v in os.environ.items() if k != "SCHUTZ_BASIS"}
            lauf = subprocess.run([SKRIPT, "deploy"], env=dict(env, HOST_APP=host, PREVIEW_USER="test",
                                  PREVIEW_PASSWORD=KENNWORT), capture_output=True, text=True, timeout=10)
            self.assertEqual(1, lauf.returncode, host)
            self.assertIn("keine Adresse der Plattform", lauf.stdout)

    def test_vorschau_in_ordnung(self):
        lauf = self.pruefe()
        self.assertEqual(0, lauf.returncode, lauf.stdout)
        self.assertEqual(["/", "/login", "/", "/actuator/prometheus"], self.server.aufrufe)
        self.assertIn("ok: noindex gesetzt", lauf.stdout)

    def test_zeitueberschreitung_wird_wiederholt(self):
        self.server.haenger = 2
        lauf = self.pruefe()
        self.assertEqual(0, lauf.returncode, lauf.stdout)
        self.assertIn("Versuch 2 von 3 ohne Antwort der App (HTTP 000)", lauf.stdout)

    def test_proxyfehler_wird_wiederholt(self):
        self.server.proxyfehler = 1
        self.assertEqual(0, self.pruefe().returncode)

    def test_dauerhaft_ohne_antwort_scheitert_nach_drei_versuchen(self):
        self.server.proxyfehler = 99
        lauf = self.pruefe()
        self.assertEqual(1, lauf.returncode)
        self.assertEqual(3, len(self.server.aufrufe))
        self.assertIn("::error::/ ohne Zugang", lauf.stdout)

    def test_offene_vorschau_scheitert_ohne_wiederholung(self):
        self.server.geschuetzt = False
        lauf = self.pruefe()
        self.assertEqual(1, lauf.returncode)
        self.assertIn("::error::/ ohne Zugang → 200, erwartet 401", lauf.stdout)
        self.assertNotIn("Versuch", lauf.stdout)

    def test_serverfehler_der_app_scheitert(self):
        self.server.startseite = 500
        lauf = self.pruefe()
        self.assertEqual(1, lauf.returncode)
        self.assertIn("/ mit Zugang → 500, erwartet 200", lauf.stdout)

    def test_fehlendes_noindex_scheitert(self):
        self.server.noindex = False
        lauf = self.pruefe()
        self.assertEqual(1, lauf.returncode)
        self.assertIn("noindex fehlt", lauf.stdout)

    def test_rollback_prueft_nur_den_zugang(self):
        self.server.noindex = False  # ein älterer Stand muss noindex nicht kennen
        self.assertEqual(0, self.pruefe("rollback").returncode)
        self.assertEqual(["/", "/"], self.server.aufrufe)

    def test_oeffentlich(self):
        self.server.geschuetzt = False
        self.assertEqual(0, self.pruefe(modus="oeffentlich").returncode)
        self.assertEqual(["/", "/actuator/prometheus"], self.server.aufrufe)

    def test_oeffentlich_noindex_nur_auf_der_pruefadresse(self):
        self.server.geschuetzt = False
        self.assertEqual(1, self.pruefe(modus="oeffentlich", host="sponsorplatz.ch").returncode)
        self.server.noindex = False
        self.assertEqual(0, self.pruefe(modus="oeffentlich", host="sponsorplatz.ch").returncode)
        self.assertEqual(1, self.pruefe(modus="oeffentlich").returncode)

    def test_unbekannter_umfang(self):
        self.assertEqual(2, self.pruefe("irgendwas").returncode)


if __name__ == "__main__":
    unittest.main()

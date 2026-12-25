#!/usr/bin/env python3
"""Prüfskript der anderen Apps: Wiederholung bei Aussetzern, keine Adressen im Log."""
import http.server
import os
import socket
import subprocess
import threading
import unittest

SKRIPT = os.path.join(os.path.dirname(__file__), "andere_apps_pruefen.sh")


class Antwort(http.server.BaseHTTPRequestHandler):
    aufrufe = 0
    ausfaelle = 0  # so viele erste Anfragen bekommen 503
    gesperrt = False  # True: immer 403 wie hinter der Länder-Sperre

    def do_GET(self):
        Antwort.aufrufe += 1
        if Antwort.gesperrt:
            self.send_response(403)
        else:
            self.send_response(503 if Antwort.aufrufe <= Antwort.ausfaelle else 200)
        self.end_headers()

    def log_message(self, *args):
        pass


def freier_port():
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]


class AndereAppsTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        cls.server = http.server.HTTPServer(("127.0.0.1", 0), Antwort)
        threading.Thread(target=cls.server.serve_forever, daemon=True).start()
        cls.gut = f"http://127.0.0.1:{cls.server.server_port}/livez"

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()

    def setUp(self):
        Antwort.aufrufe = 0
        Antwort.ausfaelle = 0
        Antwort.gesperrt = False

    def pruefe(self, adressen, *argumente):
        env = dict(os.environ, ANDERE_APPS=" ".join(adressen), ANDERE_APPS_PAUSE="0")
        return subprocess.run([SKRIPT, *argumente], env=env, capture_output=True, text=True, timeout=60)

    def test_gesunde_app(self):
        lauf = self.pruefe([self.gut])
        self.assertEqual(0, lauf.returncode)
        self.assertIn("ok: App 1", lauf.stdout)

    def test_einzelner_aussetzer_wird_wiederholt(self):
        Antwort.ausfaelle = 2
        lauf = self.pruefe([self.gut])
        self.assertEqual(0, lauf.returncode, lauf.stdout)
        self.assertEqual(3, Antwort.aufrufe)

    def test_dauerhaft_krank_scheitert_nach_drei_versuchen(self):
        tot = f"http://127.0.0.1:{freier_port()}/livez"
        lauf = self.pruefe([self.gut, tot], "nach dem Deploy")
        self.assertEqual(1, lauf.returncode)
        self.assertIn("ok: App 1", lauf.stdout)
        self.assertIn("::error::App 2 ist nach dem Deploy nicht gesund", lauf.stdout)
        self.assertIn("Versuch 3 von 3", lauf.stdout)
        self.assertNotIn("127.0.0.1", lauf.stdout + lauf.stderr)

    def test_gesperrte_app_gilt_nicht_als_krank(self):
        Antwort.gesperrt = True
        lauf = self.pruefe([self.gut])
        self.assertEqual(0, lauf.returncode, lauf.stdout)
        self.assertIn("App 1 gesperrt (HTTP 403", lauf.stdout)
        self.assertEqual(1, Antwort.aufrufe)

    def test_dauerhafter_serverfehler_scheitert(self):
        Antwort.ausfaelle = 99
        lauf = self.pruefe([self.gut])
        self.assertEqual(1, lauf.returncode)
        self.assertIn("HTTP 503", lauf.stdout)

    def test_ohne_adressen_nichts_zu_pruefen(self):
        self.assertEqual(0, self.pruefe([]).returncode)


if __name__ == "__main__":
    unittest.main()

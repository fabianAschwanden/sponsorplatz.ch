#!/usr/bin/env python3
"""Tests für schreibe_env.py: python3 -m unittest discover -s .github/scripts -p 'test_*.py'"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(__file__))
import schreibe_env as s  # noqa: E402

HASH = "$2y$05$" + "a" * 53
BETREIBER = {"BETREIBER_NAME": "Muster GmbH", "BETREIBER_ANSCHRIFT": "Musterweg 1\n6000 Musterstadt"}
BASIS = {"HOST_APP": "sponsorplatz.apps.urinet.ch", "PREVIEW_USER": "vorschau",
         "PREVIEW_PASSWORD": "ein-langes-passwort"}


def hasher(benutzer, passwort):
    return HASH


class SchreibeEnvTest(unittest.TestCase):

    def test_produktion_hat_eigene_middlewares(self):
        live = {**BASIS, **BETREIBER, "APP": "sponsorplatz-live", "HOST_APP": "sponsorplatz.ch"}
        aus = s.werte(live, hasher)
        self.assertEqual(aus["SPONSORPLATZ_MIDDLEWARES"],
                         "sponsorplatz-live-drossel,sponsorplatz-live-vorschau,sponsorplatz-live-noindex")
        self.assertEqual(aus["BASIS_URL"], "https://sponsorplatz.ch")
        aus = s.werte({**live, "SITE_MODE": "oeffentlich"}, hasher)
        self.assertEqual(aus["SPONSORPLATZ_MIDDLEWARES"], "sponsorplatz-live-drossel")

    def test_produktion_nie_mit_demodaten(self):
        for modus in ("vorschau", "oeffentlich"):
            with self.assertRaises(s.Fehler):
                s.werte({**BASIS, **BETREIBER, "APP": "sponsorplatz-live", "SITE_MODE": modus,
                         "SPONSORPLATZ_PROFILE": "prod,demo"}, hasher)

    def test_unbekannte_app(self):
        with self.assertRaises(s.Fehler):
            s.werte({**BASIS, "APP": "andere"}, hasher)

    def test_vorschau_ist_der_normalfall(self):
        w = s.werte(dict(BASIS), hasher)
        self.assertEqual(w["VORSCHAU_BENUTZER"], "vorschau:" + HASH)
        self.assertEqual(w["SPONSORPLATZ_MIDDLEWARES"], "sponsorplatz-drossel,sponsorplatz-vorschau,sponsorplatz-noindex")
        self.assertEqual(w["SPONSORPLATZ_PROFILE"], "prod")
        self.assertEqual(w["BASIS_URL"], "https://sponsorplatz.apps.urinet.ch")

    def test_oeffentlich_ohne_vorschau_schutz(self):
        w = s.werte(dict(BETREIBER, APP="sponsorplatz-live", HOST_APP="sponsorplatz.ch", SITE_MODE="oeffentlich"), hasher)
        self.assertEqual(w["VORSCHAU_BENUTZER"], "")
        self.assertEqual(w["SPONSORPLATZ_MIDDLEWARES"], "sponsorplatz-live-drossel")

    def test_demo_wird_nie_oeffentlich(self):
        with self.assertRaisesRegex(s.Fehler, "Demo"):
            s.werte(dict(BETREIBER, HOST_APP="sponsorplatz.ch", SITE_MODE="oeffentlich"), hasher)

    def test_oeffentlich_nur_auf_der_domain(self):
        with self.assertRaisesRegex(s.Fehler, "LIVE_HOST_APP"):
            s.werte(dict(BETREIBER, APP="sponsorplatz-live", HOST_APP="sponsorplatz-live.apps.urinet.ch",
                         SITE_MODE="oeffentlich"), hasher)

    def test_oeffentlich_mit_demo_wird_abgelehnt(self):
        with self.assertRaises(s.Fehler):
            s.werte(dict(BETREIBER, APP="sponsorplatz-live", HOST_APP="sponsorplatz.ch", SITE_MODE="oeffentlich",
                         SPONSORPLATZ_PROFILE="prod,demo"), hasher)

    def test_vorschau_mit_demo_ist_erlaubt(self):
        w = s.werte(dict(BASIS, SPONSORPLATZ_PROFILE="prod,demo"), hasher)
        self.assertEqual(w["SPONSORPLATZ_PROFILE"], "prod,demo")

    def test_unbekannte_werte_werden_abgelehnt(self):
        for name, wert in [("SITE_MODE", "offen"), ("SPONSORPLATZ_PROFILE", "dev"),
                           ("HOST_APP", "kein host"), ("PREVIEW_USER", "Vor Schau"),
                           ("PREVIEW_PASSWORD", "kurz"), ("PREVIEW_PASSWORD", "zwei\nzeilen-lang-genug"),
                           ("SPONSORPLATZ_ADMIN_EMAIL", "a@b.ch, c@d.ch"), ("SMTP_HOST", "host mit leer"),
                           ("SMTP_USER", "ohne-at"), ("SMTP_PORT", "abc")]:
            with self.subTest(name=name), self.assertRaises(s.Fehler):
                s.werte(dict(BASIS, **{name: wert}), hasher)

    def test_fehlermeldung_nennt_den_wert_nicht(self):
        with self.assertRaises(s.Fehler) as kontext:
            s.werte(dict(BASIS, PREVIEW_PASSWORD="geheim"), hasher)
        self.assertNotIn("geheim", str(kontext.exception))

    def test_hash_in_unerwarteter_form_wird_abgelehnt(self):
        with self.assertRaises(s.Fehler):
            s.werte(dict(BASIS), lambda b, p: "klartext")

    def test_mail_live_ist_standardmaessig_aus(self):
        w = s.werte(dict(BASIS), hasher)
        self.assertEqual(w["SPONSORPLATZ_MAIL_LIVE"], "false")
        self.assertEqual(w["SPONSORPLATZ_MAIL_TEST_EMPFAENGER"], "")

    def test_mail_live_mit_server_und_ohne_demo(self):
        w = s.werte(dict(BASIS, MAIL_LIVE="true", SMTP_HOST="mail.example.ch"), hasher)
        self.assertEqual(w["SPONSORPLATZ_MAIL_LIVE"], "true")

    def test_mail_live_wird_abgelehnt(self):
        for zusatz in [{"MAIL_LIVE": "ja", "SMTP_HOST": "mail.example.ch"},
                       {"MAIL_LIVE": "true"},
                       {"MAIL_LIVE": "true", "SMTP_HOST": "mail.example.ch",
                        "SPONSORPLATZ_PROFILE": "prod,demo"},
                       {"MAIL_TEST_EMPFAENGER": "a@b.ch, c@d.ch"}]:
            with self.subTest(zusatz=zusatz), self.assertRaises(s.Fehler):
                s.werte(dict(BASIS, **zusatz), hasher)

    def test_test_empfaenger_wird_uebernommen(self):
        w = s.werte(dict(BASIS, MAIL_TEST_EMPFAENGER="test@example.ch"), hasher)
        self.assertEqual(w["SPONSORPLATZ_MAIL_TEST_EMPFAENGER"], "test@example.ch")

    def test_mail_nur_mit_server(self):
        ohne = s.werte(dict(BASIS), hasher)
        mit = s.werte(dict(BASIS, SMTP_HOST="mail.muster.example", SMTP_USER="post@muster.example"), hasher)
        self.assertEqual((ohne["SMTP_AUTH"], ohne["SMTP_STARTTLS"]), ("false", "false"))
        self.assertEqual((mit["SMTP_AUTH"], mit["SMTP_STARTTLS"]), ("true", "true"))

    def test_vorschau_ohne_betreiber_bleibt_gesperrt_fuer_oeffentlich(self):
        w = s.werte(dict(BASIS), hasher)
        self.assertEqual(w["SPONSORPLATZ_OEFFENTLICH"], "false")
        self.assertEqual(w["SPONSORPLATZ_BETREIBER_NAME"], "")

    def test_oeffentlich_ohne_betreiber_wird_abgelehnt(self):
        for fehlt in ("BETREIBER_NAME", "BETREIBER_ANSCHRIFT"):
            umgebung = dict(BETREIBER, APP="sponsorplatz-live", HOST_APP="sponsorplatz.ch", SITE_MODE="oeffentlich")
            umgebung[fehlt] = "  "
            with self.assertRaises(s.Fehler):
                s.werte(umgebung, hasher)

    def test_oeffentlich_mit_betreiber(self):
        w = s.werte(dict(BETREIBER, APP="sponsorplatz-live", HOST_APP="sponsorplatz.ch", SITE_MODE="oeffentlich",
                         BETREIBER_UID="CHE-123.456.789 MWST", BETREIBER_KONTAKT="kontakt@example.ch"), hasher)
        self.assertEqual(w["SPONSORPLATZ_OEFFENTLICH"], "true")
        self.assertEqual(w["SPONSORPLATZ_BETREIBER_ANSCHRIFT"], "Musterweg 1, 6000 Musterstadt")
        self.assertEqual(w["SPONSORPLATZ_BETREIBER_UID"], "CHE-123.456.789 MWST")
        s.als_text(w)

    def test_betreiber_werte_werden_geprueft(self):
        for name, wert in (("BETREIBER_UID", "123"), ("BETREIBER_KONTAKT", "keine-adresse")):
            with self.assertRaises(s.Fehler):
                s.werte(dict(BASIS, **{name: wert}), hasher)

    def test_text_in_einfachen_anfuehrungszeichen(self):
        text = s.als_text({"VORSCHAU_BENUTZER": "vorschau:" + HASH, "LEER": ""})
        self.assertEqual(text, "VORSCHAU_BENUTZER='vorschau:" + HASH + "'\nLEER=''\n")
        with self.assertRaises(s.Fehler):
            s.als_text({"X": "mit'zeichen"})

    @unittest.skipUnless(any(os.access(os.path.join(p, "htpasswd"), os.X_OK)
                             for p in os.environ.get("PATH", "").split(os.pathsep)), "htpasswd fehlt")
    def test_echter_hash_hat_die_erwartete_form(self):
        self.assertRegex(s.bcrypt_hash("vorschau", "ein-langes-passwort"), s.BCRYPT)


if __name__ == "__main__":
    unittest.main()

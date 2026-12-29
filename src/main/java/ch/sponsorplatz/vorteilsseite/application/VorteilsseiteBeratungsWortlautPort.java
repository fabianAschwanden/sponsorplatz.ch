package ch.sponsorplatz.vorteilsseite.application;

import java.util.Locale;

public interface VorteilsseiteBeratungsWortlautPort {

    String einwilligungsWortlaut(String vereinName, String empfaengerin, Locale sprache);
}

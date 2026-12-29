package ch.sponsorplatz.anlass.application;

import java.util.Locale;

public interface AnlassWortlautPort {

    String einwilligungsWortlaut(String vereinName, String empfaengerin, Locale sprache);
}

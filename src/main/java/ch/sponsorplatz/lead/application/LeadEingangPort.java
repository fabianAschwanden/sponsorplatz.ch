package ch.sponsorplatz.lead.application;

public interface LeadEingangPort {

    LeadAnlageErgebnis legeKontaktAn(LeadEingabe eingabe, boolean einwilligung, String einwilligungsWortlaut);
}

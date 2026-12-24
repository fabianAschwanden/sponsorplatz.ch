package ch.sponsorplatz.vorteilsseite.application;

public record VorteilsseiteTeilenKitView(
        String vereinName,
        String partnerinAnzeige,
        String kurzlink,
        String adresse,
        String linkBeschreibung,
        String chatText,
        String mailBetreff,
        String mailText,
        String mailtoAdresse,
        String qrCodeDataUrl,
        boolean nichtVerteilen,
        String verteilHinweis) {
}

package ch.sponsorplatz.shared.config;

/**
 * Zentrale Konstanten für Model-Attribut-Keys.
 * Verhindert Tippfehler-Bugs zwischen Controller und Template.
 */
public final class ModelAttributeNames {

    public static final String AKTIVE_SEITE = "aktiveSeite";
    public static final String SPONSOR_ART_ANSICHT = "sponsorArtAnsicht";
    public static final String SPONSOR_ARTEN = "sponsorArten";
    public static final String SPONSOR_PROGRAMME = "sponsorProgramme";
    public static final String SPONSOR_MARKEN = "sponsorMarken";
    public static final String MARKEN_SLUG = "markenSlug";
    public static final String VORTEILSSEITE_VIEW = "vorteilsseite";
    public static final String FEHLERMELDUNG = "fehlermeldung";
    public static final String ERFOLGS_MELDUNG = "erfolgsMeldung";

    private ModelAttributeNames() {
    }
}

package ch.sponsorplatz.vorteilsseite.adapter.in.web;

public class VorteilsseiteEinstellungenForm {

    private boolean partnerinMitNamen;
    private String einloesenSchritte;

    public boolean isPartnerinMitNamen() {
        return partnerinMitNamen;
    }

    public void setPartnerinMitNamen(boolean partnerinMitNamen) {
        this.partnerinMitNamen = partnerinMitNamen;
    }

    public String getEinloesenSchritte() {
        return einloesenSchritte;
    }

    public void setEinloesenSchritte(String einloesenSchritte) {
        this.einloesenSchritte = einloesenSchritte;
    }
}

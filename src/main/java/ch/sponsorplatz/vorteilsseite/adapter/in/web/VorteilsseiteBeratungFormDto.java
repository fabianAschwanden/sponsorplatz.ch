package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class VorteilsseiteBeratungFormDto {

    @NotBlank(message = "{vorteilsseite.beratung.validierung.vorname}")
    @Size(max = 80, message = "{vorteilsseite.beratung.validierung.laenge}")
    private String vorname;

    @NotBlank(message = "{vorteilsseite.beratung.validierung.nachname}")
    @Size(max = 80, message = "{vorteilsseite.beratung.validierung.laenge}")
    private String nachname;

    @Size(max = 40, message = "{vorteilsseite.beratung.validierung.laenge}")
    private String telefon;

    @Email(message = "{vorteilsseite.beratung.validierung.email}")
    @Size(max = 254, message = "{vorteilsseite.beratung.validierung.laenge}")
    private String email;

    private String homepage;

    private boolean einwilligung;

    @Size(max = 64, message = "{vorteilsseite.beratung.validierung.laenge}")
    private String einwilligungsKennung;

    @AssertTrue(message = "{vorteilsseite.beratung.validierung.kontaktweg}")
    public boolean isKontaktwegVorhanden() {
        return nichtLeer(telefon) || nichtLeer(email);
    }

    @AssertTrue(message = "{vorteilsseite.beratung.validierung.einwilligung}")
    public boolean isEinwilligungErteilt() {
        return einwilligung;
    }

    private boolean nichtLeer(String wert) {
        return wert != null && !wert.isBlank();
    }

    public String getVorname() { return vorname; }
    public void setVorname(String vorname) { this.vorname = vorname; }
    public String getNachname() { return nachname; }
    public void setNachname(String nachname) { this.nachname = nachname; }
    public String getTelefon() { return telefon; }
    public void setTelefon(String telefon) { this.telefon = telefon; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getHomepage() { return homepage; }
    public void setHomepage(String homepage) { this.homepage = homepage; }
    public boolean isEinwilligung() { return einwilligung; }
    public void setEinwilligung(boolean einwilligung) { this.einwilligung = einwilligung; }
    public String getEinwilligungsKennung() { return einwilligungsKennung; }
    public void setEinwilligungsKennung(String einwilligungsKennung) {
        this.einwilligungsKennung = einwilligungsKennung;
    }
}

package ch.sponsorplatz.pilotanfrage.adapter.in.web;

import ch.sponsorplatz.pilotanfrage.application.PilotEinladungEingabe;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class PilotEinladungFormDto {

    @NotBlank(message = "{pilot.einladung.validierung.verein}")
    @Size(max = 150, message = "{pilot.einladung.validierung.laenge}")
    private String vereinsName;

    @NotBlank(message = "{pilot.einladung.validierung.email}")
    @Email(message = "{pilot.einladung.validierung.email}")
    @Size(max = 254, message = "{pilot.einladung.validierung.laenge}")
    private String email;

    @Size(max = 300, message = "{pilot.einladung.validierung.laenge}")
    private String nachricht;

    public PilotEinladungEingabe zuEingabe() {
        return new PilotEinladungEingabe(vereinsName, email, nachricht);
    }

    public String getVereinsName() { return vereinsName; }
    public void setVereinsName(String vereinsName) { this.vereinsName = vereinsName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getNachricht() { return nachricht; }
    public void setNachricht(String nachricht) { this.nachricht = nachricht; }
}

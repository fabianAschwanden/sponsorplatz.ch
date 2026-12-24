package ch.sponsorplatz.anfrage;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Form-DTO für eine neue Sponsoring-Anfrage.
 */
public class AnfrageFormDto {

    private UUID paketId;

    @NotBlank(message = "{anfrageNeu.fehler.nachrichtPflicht}")
    @Size(min = 10, max = 2000, message = "{anfrageNeu.fehler.nachrichtLaenge}")
    private String nachricht;

    @NotBlank(message = "{anfrageNeu.fehler.kontaktNamePflicht}")
    @Size(max = 255)
    private String kontaktName;

    @NotBlank(message = "{anfrageNeu.fehler.kontaktEmailPflicht}")
    @Email(message = "{anfrageNeu.fehler.kontaktEmailUngueltig}")
    @Size(max = 255)
    private String kontaktEmail;

    public UUID getPaketId() { return paketId; }
    public void setPaketId(UUID paketId) { this.paketId = paketId; }

    public String getNachricht() { return nachricht; }
    public void setNachricht(String nachricht) { this.nachricht = nachricht; }

    public String getKontaktName() { return kontaktName; }
    public void setKontaktName(String kontaktName) { this.kontaktName = kontaktName; }

    public String getKontaktEmail() { return kontaktEmail; }
    public void setKontaktEmail(String kontaktEmail) { this.kontaktEmail = kontaktEmail; }
}


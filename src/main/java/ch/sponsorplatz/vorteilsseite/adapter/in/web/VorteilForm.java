package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class VorteilForm {

    @NotNull(message = "{vorteilsseite.pflege.feld.pflicht}")
    private VorteilArt art;

    @NotBlank(message = "{vorteilsseite.pflege.feld.pflicht}")
    @Size(max = 160, message = "{vorteilsseite.pflege.titel.laenge}")
    private String titel;

    @NotBlank(message = "{vorteilsseite.pflege.feld.pflicht}")
    private String kurztext;

    @NotNull(message = "{vorteilsseite.pflege.feld.pflicht}")
    private VorteilZielgruppe zielgruppe;

    @NotBlank(message = "{vorteilsseite.pflege.feld.pflicht}")
    private String hinweisPartnerin;

    @NotBlank(message = "{vorteilsseite.pflege.feld.pflicht}")
    private String hinweisAnderswo;

    private LocalDate gueltigBis;

    public VorteilArt getArt() {
        return art;
    }

    public void setArt(VorteilArt art) {
        this.art = art;
    }

    public String getTitel() {
        return titel;
    }

    public void setTitel(String titel) {
        this.titel = titel;
    }

    public String getKurztext() {
        return kurztext;
    }

    public void setKurztext(String kurztext) {
        this.kurztext = kurztext;
    }

    public VorteilZielgruppe getZielgruppe() {
        return zielgruppe;
    }

    public void setZielgruppe(VorteilZielgruppe zielgruppe) {
        this.zielgruppe = zielgruppe;
    }

    public String getHinweisPartnerin() {
        return hinweisPartnerin;
    }

    public void setHinweisPartnerin(String hinweisPartnerin) {
        this.hinweisPartnerin = hinweisPartnerin;
    }

    public String getHinweisAnderswo() {
        return hinweisAnderswo;
    }

    public void setHinweisAnderswo(String hinweisAnderswo) {
        this.hinweisAnderswo = hinweisAnderswo;
    }

    public LocalDate getGueltigBis() {
        return gueltigBis;
    }

    public void setGueltigBis(LocalDate gueltigBis) {
        this.gueltigBis = gueltigBis;
    }
}

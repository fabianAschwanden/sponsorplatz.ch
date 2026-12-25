package ch.sponsorplatz.anlass.adapter.in.web;

import ch.sponsorplatz.anlass.application.AnlassVerwaltungView;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class AnlassVerwaltungsForm {

    private boolean oeffentlich;

    @Size(max = 1200, message = "{anlass.validierung.angebote}")
    private String angeboteAmStand;

    private UUID engagementId;

    private boolean wettbewerbAktiv;

    public boolean isOeffentlich() {
        return oeffentlich;
    }

    public void setOeffentlich(boolean oeffentlich) {
        this.oeffentlich = oeffentlich;
    }

    public String getAngeboteAmStand() {
        return angeboteAmStand;
    }

    public void setAngeboteAmStand(String angeboteAmStand) {
        this.angeboteAmStand = angeboteAmStand;
    }

    public UUID getEngagementId() {
        return engagementId;
    }

    public void setEngagementId(UUID engagementId) {
        this.engagementId = engagementId;
    }

    public boolean isWettbewerbAktiv() {
        return wettbewerbAktiv;
    }

    public void setWettbewerbAktiv(boolean wettbewerbAktiv) {
        this.wettbewerbAktiv = wettbewerbAktiv;
    }

    public static AnlassVerwaltungsForm von(AnlassVerwaltungView view) {
        AnlassVerwaltungsForm form = new AnlassVerwaltungsForm();
        form.setOeffentlich(view.oeffentlich());
        form.setAngeboteAmStand(view.angeboteAmStand());
        form.setEngagementId(view.engagementId());
        form.setWettbewerbAktiv(view.wettbewerbAktiv());
        return form;
    }
}

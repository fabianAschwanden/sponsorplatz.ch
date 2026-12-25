package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import ch.sponsorplatz.vorteilsseite.application.PartnerbetriebView;
import ch.sponsorplatz.vorteilsseite.domain.Partnerbetrieb;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class PartnerbetriebForm {

    private UUID id;

    @NotBlank(message = "{vorteilsseite.partnerbetrieb.validierung.pflicht}")
    @Size(max = 120, message = "{vorteilsseite.partnerbetrieb.validierung.name}")
    private String name;

    @NotBlank(message = "{vorteilsseite.partnerbetrieb.validierung.pflicht}")
    @Size(max = 120, message = "{vorteilsseite.partnerbetrieb.validierung.ort}")
    private String ort;

    @NotBlank(message = "{vorteilsseite.partnerbetrieb.validierung.pflicht}")
    @Size(max = 500, message = "{vorteilsseite.partnerbetrieb.validierung.vorteil}")
    private String vorteil;

    @Size(max = 2048, message = "{vorteilsseite.partnerbetrieb.validierung.linkLaenge}")
    private String link;

    private UUID organisationId;

    @AssertTrue(message = "{vorteilsseite.partnerbetrieb.validierung.linkHttps}")
    public boolean isLinkSicher() {
        return Partnerbetrieb.istSichererLink(link);
    }

    public static PartnerbetriebForm aus(PartnerbetriebView view) {
        PartnerbetriebForm form = new PartnerbetriebForm();
        form.id = view.id();
        form.name = view.name();
        form.ort = view.ort();
        form.vorteil = view.vorteil();
        form.link = view.link();
        form.organisationId = view.organisationId();
        return form;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getOrt() {
        return ort;
    }

    public void setOrt(String ort) {
        this.ort = ort;
    }

    public String getVorteil() {
        return vorteil;
    }

    public void setVorteil(String vorteil) {
        this.vorteil = vorteil;
    }

    public String getLink() {
        return link;
    }

    public void setLink(String link) {
        this.link = link;
    }

    public UUID getOrganisationId() {
        return organisationId;
    }

    public void setOrganisationId(UUID organisationId) {
        this.organisationId = organisationId;
    }
}

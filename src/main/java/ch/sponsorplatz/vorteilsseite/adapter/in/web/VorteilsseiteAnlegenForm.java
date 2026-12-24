package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public class VorteilsseiteAnlegenForm {

    @NotNull(message = "{vorteilsseite.pflege.feld.pflicht}")
    private UUID vereinId;

    public UUID getVereinId() {
        return vereinId;
    }

    public void setVereinId(UUID vereinId) {
        this.vereinId = vereinId;
    }
}

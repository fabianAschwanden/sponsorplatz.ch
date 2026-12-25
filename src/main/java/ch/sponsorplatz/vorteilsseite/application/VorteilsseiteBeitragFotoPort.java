package ch.sponsorplatz.vorteilsseite.application;

import java.util.List;
import java.util.UUID;

public interface VorteilsseiteBeitragFotoPort {

    List<BeitragFotoView> findeFotos(UUID organisationId);

    boolean gehoertZuOrganisation(UUID organisationId, UUID fotoId);

    UUID speichereFoto(UUID organisationId, String dateiname, String contentType, byte[] inhalt);
}

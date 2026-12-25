package ch.sponsorplatz.sponsorart.application;

import ch.sponsorplatz.sponsorart.domain.MarkenProgramm;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface SponsorArtSpeicherPort {

    Optional<SponsorProfilDaten> findeProfil(UUID organisationId);

    List<LokalerPartnerView> findeGepruefteLokalePartner();

    Optional<LokalerPartnerView> findeGeprueftenLokalenPartner(UUID organisationId);

    List<SponsorMarkeView> findeMarken();

    List<SponsorMarkeView> findeMarkenFuerVerwaltung();

    List<AgenturMarktgebietDaten> findeAgenturenFuerMarke(UUID markeId);

    List<MarkenProgramm> findeProgramme(UUID markeId);

    Optional<MarkenProgramm> findeProgramm(UUID programmId);

    void speichereProfil(UUID organisationId, SponsorArt art, UUID markeId, Set<UUID> marktgebiete);

    void setzeArtAusPilot(UUID organisationId, SponsorArt art);

    UUID legeProgrammAn(MarkenProgramm programm);

    void setzeProgrammAktiv(UUID markeId, UUID programmId, boolean aktiv);

    void speichereTeilnahmen(UUID sponsorId, Set<UUID> programmIds);

    void setzePilotZugang(UUID markeId, boolean freigeschaltet);

    record SponsorProfilDaten(SponsorArt art, UUID markeId, Set<UUID> marktgebiete, Set<UUID> programmIds) {
        public SponsorProfilDaten {
            marktgebiete = Set.copyOf(marktgebiete);
            programmIds = Set.copyOf(programmIds);
        }
    }

    record SponsorMarkeView(UUID id, String slug, String name, boolean pilotZugang) {
    }

    record LokalerPartnerView(UUID id, String slug, String name) {
    }

    record AgenturMarktgebietDaten(
            UUID agenturId, String slug, String name, UUID marktgebietId, String marktgebiet) {
    }
}

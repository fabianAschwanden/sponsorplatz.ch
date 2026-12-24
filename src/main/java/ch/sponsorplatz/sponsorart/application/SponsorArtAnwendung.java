package ch.sponsorplatz.sponsorart.application;

import ch.sponsorplatz.sponsorart.domain.MarkenProgramm;
import ch.sponsorplatz.sponsorart.domain.SponsorArt;
import ch.sponsorplatz.sponsorart.domain.SponsorProfilRegeln;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class SponsorArtAnwendung {

    private final SponsorArtSpeicherPort speicher;
    private final SponsorOrganisationPort organisationen;
    private final SponsorRegionPort regionen;

    public SponsorArtAnwendung(
            SponsorArtSpeicherPort speicher,
            SponsorOrganisationPort organisationen,
            SponsorRegionPort regionen) {
        this.speicher = speicher;
        this.organisationen = organisationen;
        this.regionen = regionen;
    }

    @Transactional(readOnly = true)
    public SponsorArtAnsicht profil(String slug, UUID benutzerId) {
        SponsorOrganisationPort.OrganisationDaten sponsor = findeSponsor(slug);
        pruefeBearbeitungsrecht(benutzerId, sponsor.id());
        SponsorArtSpeicherPort.SponsorProfilDaten profil = speicher.findeProfil(sponsor.id())
                .orElse(new SponsorArtSpeicherPort.SponsorProfilDaten(null, null, Set.of(), Set.of()));
        List<MarkenProgramm> programme = erlaubteProgramme(profil);
        return new SponsorArtAnsicht(sponsor.slug(), sponsor.name(), profil.art(), profil.markeId(),
                speicher.findeMarken(), regionen.alleRegionen(), profil.marktgebiete(),
                programme, profil.programmIds());
    }

    @Transactional
    public void speichereProfil(
            String slug, SponsorArt art, UUID markeId, Set<UUID> marktgebiete, UUID benutzerId) {
        SponsorOrganisationPort.OrganisationDaten sponsor = findeSponsor(slug);
        pruefeBearbeitungsrecht(benutzerId, sponsor.id());
        Set<UUID> regionIds = marktgebiete == null ? Set.of() : Set.copyOf(marktgebiete);
        SponsorProfilRegeln.validiere(sponsor.id(), art, markeId, regionIds);
        if (art == SponsorArt.AGENTUR && !organisationen.istMarke(markeId)) {
            throw new IllegalArgumentException("Die ausgewählte Organisation ist keine Marke.");
        }
        Set<UUID> bekannteRegionen = regionen.alleRegionen().stream()
                .map(SponsorRegionPort.RegionDaten::id).collect(java.util.stream.Collectors.toSet());
        if (!bekannteRegionen.containsAll(regionIds)) {
            throw new IllegalArgumentException("Wähle nur vorhandene Regionen für das Marktgebiet.");
        }
        speicher.speichereProfil(sponsor.id(), art, markeId, regionIds);
    }

    @Transactional
    public void erfasseSponsorArtAusPilot(UUID organisationId, SponsorArt art) {
        SponsorOrganisationPort.OrganisationDaten sponsor = organisationen.findeNachId(organisationId)
                .filter(SponsorOrganisationPort.OrganisationDaten::sponsor)
                .orElseThrow(() -> new IllegalArgumentException("Die Sponsor-Organisation wurde nicht gefunden."));
        if (art != null) {
            speicher.setzeArtAusPilot(sponsor.id(), art);
        }
    }

    @Transactional
    public void speichereTeilnahmen(String slug, Set<UUID> programmIds, UUID benutzerId) {
        SponsorOrganisationPort.OrganisationDaten sponsor = findeSponsor(slug);
        pruefeBearbeitungsrecht(benutzerId, sponsor.id());
        SponsorArtSpeicherPort.SponsorProfilDaten profil = speicher.findeProfil(sponsor.id())
                .orElseThrow(() -> new IllegalArgumentException("Erfasst zuerst die Sponsor-Art im Profil."));
        if (profil.art() != SponsorArt.AGENTUR && profil.art() != SponsorArt.LOKALER_PARTNER) {
            throw new IllegalArgumentException("Nur Agenturen und lokale Partner können Programme auswählen.");
        }
        Set<UUID> gewuenscht = programmIds == null ? Set.of() : Set.copyOf(programmIds);
        for (UUID programmId : gewuenscht) {
            MarkenProgramm programm = findeProgramm(programmId);
            SponsorProfilRegeln.pruefeProgrammTeilnahme(
                    profil.art(), profil.markeId(), programm.markeId(), programm.aktiv());
        }
        speicher.speichereTeilnahmen(sponsor.id(), gewuenscht);
    }

    @Transactional(readOnly = true)
    public List<MarkenProgramm> programme(String markenSlug, UUID benutzerId) {
        SponsorOrganisationPort.OrganisationDaten marke = findeMarke(markenSlug);
        pruefeBearbeitungsrecht(benutzerId, marke.id());
        return speicher.findeProgramme(marke.id());
    }

    @Transactional
    public UUID legeProgrammAn(
            String markenSlug, String name, String beschreibung, UUID benutzerId) {
        SponsorOrganisationPort.OrganisationDaten marke = findeMarke(markenSlug);
        pruefeBearbeitungsrecht(benutzerId, marke.id());
        MarkenProgramm programm = new MarkenProgramm(UUID.randomUUID(), marke.id(), name, beschreibung, true);
        return speicher.legeProgrammAn(programm);
    }

    @Transactional
    public void setzeProgrammAktiv(
            String markenSlug, UUID programmId, boolean aktiv, UUID benutzerId) {
        SponsorOrganisationPort.OrganisationDaten marke = findeMarke(markenSlug);
        pruefeBearbeitungsrecht(benutzerId, marke.id());
        findeProgrammFuerMarke(programmId, marke.id());
        speicher.setzeProgrammAktiv(marke.id(), programmId, aktiv);
    }

    @Transactional(readOnly = true)
    public List<SponsorArtSpeicherPort.SponsorMarkeView> markenFuerVerwaltung(UUID benutzerId) {
        pruefeAdmin(benutzerId);
        return speicher.findeMarkenFuerVerwaltung();
    }

    @Transactional(readOnly = true)
    public List<SponsorRegionPort.RegionDaten> regionen() {
        return regionen.alleRegionen();
    }

    @Transactional
    public void setzePilotZugang(UUID markeId, boolean freigeschaltet, UUID benutzerId) {
        pruefeAdmin(benutzerId);
        if (!organisationen.istMarke(markeId)) {
            throw new IllegalArgumentException("Die Organisation ist keine Marke.");
        }
        speicher.setzePilotZugang(markeId, freigeschaltet);
    }

    @Transactional(readOnly = true)
    public boolean markeHatPilotZugang(String name) {
        return findeMarkeMitPilotZugang(name).isPresent();
    }

    @Transactional(readOnly = true)
    public java.util.Optional<UUID> findeMarkeMitPilotZugang(String name) {
        return findeMarkeNachName(name)
                .filter(SponsorArtSpeicherPort.SponsorMarkeView::pilotZugang)
                .map(SponsorArtSpeicherPort.SponsorMarkeView::id);
    }

    @Transactional(readOnly = true)
    public java.util.Optional<SponsorArtSpeicherPort.SponsorMarkeView> findeMarkeNachName(String name) {
        if (name == null || name.isBlank()) {
            return java.util.Optional.empty();
        }
        List<SponsorArtSpeicherPort.SponsorMarkeView> passende = speicher.findeMarken().stream()
                .filter(marke -> marke.name().equalsIgnoreCase(name.strip()))
                .toList();
        return passende.size() == 1
                ? java.util.Optional.of(passende.getFirst())
                : java.util.Optional.empty();
    }

    private MarkenProgramm findeProgramm(UUID programmId) {
        return speicher.findeProgramm(programmId)
                .orElseThrow(() -> new IllegalArgumentException("Das Programm wurde nicht gefunden."));
    }

    private List<MarkenProgramm> erlaubteProgramme(SponsorArtSpeicherPort.SponsorProfilDaten profil) {
        if (profil.art() == SponsorArt.AGENTUR && profil.markeId() != null) {
            return speicher.findeProgramme(profil.markeId()).stream().filter(MarkenProgramm::aktiv).toList();
        }
        if (profil.art() == SponsorArt.LOKALER_PARTNER) {
            return speicher.findeMarken().stream()
                    .filter(SponsorArtSpeicherPort.SponsorMarkeView::pilotZugang)
                    .flatMap(marke -> speicher.findeProgramme(marke.id()).stream())
                    .filter(MarkenProgramm::aktiv).toList();
        }
        return List.of();
    }

    private void findeProgrammFuerMarke(UUID programmId, UUID markeId) {
        boolean vorhanden = speicher.findeProgramme(markeId).stream()
                .anyMatch(programm -> programm.id().equals(programmId));
        if (!vorhanden) {
            throw new IllegalArgumentException("Das Programm gehört nicht zu dieser Marke.");
        }
    }

    private SponsorOrganisationPort.OrganisationDaten findeSponsor(String slug) {
        SponsorOrganisationPort.OrganisationDaten organisation = organisationen.findeNachSlug(slug)
                .orElseThrow(() -> new IllegalArgumentException("Die Organisation wurde nicht gefunden."));
        if (!organisation.sponsor()) {
            throw new IllegalArgumentException("Für diese Organisation gibt es kein Sponsor-Profil.");
        }
        return organisation;
    }

    private SponsorOrganisationPort.OrganisationDaten findeMarke(String slug) {
        SponsorOrganisationPort.OrganisationDaten organisation = organisationen.findeNachSlug(slug)
                .orElseThrow(() -> new IllegalArgumentException("Die Organisation wurde nicht gefunden."));
        if (!organisationen.istMarke(organisation.id())) {
            throw new IllegalArgumentException("Die Organisation ist keine Marke.");
        }
        return organisation;
    }

    private void pruefeBearbeitungsrecht(UUID benutzerId, UUID organisationId) {
        if (!organisationen.istPlattformAdmin(benutzerId)
                && !organisationen.kannBearbeiten(benutzerId, organisationId)) {
            throw new SponsorArtZugriffVerweigertException();
        }
    }

    private void pruefeAdmin(UUID benutzerId) {
        if (!organisationen.istPlattformAdmin(benutzerId)) {
            throw new SponsorArtZugriffVerweigertException();
        }
    }
}

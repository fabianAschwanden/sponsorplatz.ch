package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVormerkMailPort.PilotAnfrageVorgemerktEvent;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.region.application.StufenPruefung;
import ch.sponsorplatz.region.domain.Stufe;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class PilotAnfrageVerwaltungService {

    private final PilotAnfrageVerwaltungAblage ablage;
    private final PilotAnfrageAdminRechtePort rechte;
    private final PilotOrganisationZugangPort zugang;
    private final PilotAnfrageProtokollPort protokoll;
    private final PilotAnfrageVormerkMailPort vormerkMail;
    private final PilotMarkeZugangPort markeZugang;
    private final PilotOrganisationDublettenPort organisationsDubletten;
    private final PilotPaketEntwurfService paketEntwurf;
    private final StufenPruefung stufenPruefung;
    private final Clock clock;

    public PilotAnfrageVerwaltungService(
            PilotAnfrageVerwaltungAblage ablage,
            PilotAnfrageAdminRechtePort rechte,
            PilotOrganisationZugangPort zugang,
            PilotAnfrageProtokollPort protokoll,
            PilotAnfrageVormerkMailPort vormerkMail,
            PilotMarkeZugangPort markeZugang,
            PilotOrganisationDublettenPort organisationsDubletten,
            PilotPaketEntwurfService paketEntwurf,
            StufenPruefung stufenPruefung,
            Clock clock) {
        this.ablage = ablage;
        this.rechte = rechte;
        this.zugang = zugang;
        this.protokoll = protokoll;
        this.vormerkMail = vormerkMail;
        this.markeZugang = markeZugang;
        this.organisationsDubletten = organisationsDubletten;
        this.paketEntwurf = paketEntwurf;
        this.stufenPruefung = stufenPruefung;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PilotAnfrageVerwaltungView> findeAlle(UUID benutzerId, PilotAnfrageStatus status) {
        pruefeAdmin(benutzerId);
        return ablage.findeAlle(status).stream()
                .map(this::ergänzeBestehendeOrganisation)
                .toList();
    }

    @Transactional
    public PilotAnfrageZusageErgebnis sageZu(
            UUID anfrageId, UUID benutzerId, boolean bestehendeMarkeBestaetigen) {
        return sageZu(anfrageId, benutzerId, bestehendeMarkeBestaetigen, false);
    }

    @Transactional
    public PilotAnfrageZusageErgebnis sageZu(
            UUID anfrageId, UUID benutzerId,
            boolean bestehendeMarkeBestaetigen, boolean gleicheOrganisationBestaetigen) {
        pruefeAdmin(benutzerId);
        PilotAnfrageVerwaltungView anfrage = ladeFuerEntscheid(anfrageId);
        PilotMarkeZugangPort.PilotMarke bestehendeMarke =
                findeBestehendeMarke(anfrage, true).orElse(null);
        if (bestehendeMarke != null && bestehendeMarke.hatMitglieder()) {
            return PilotAnfrageZusageErgebnis.MARKE_HAT_MITGLIEDER;
        }
        if (bestehendeMarke != null && bestehendeMarke.hatOffeneEinladungen()) {
            return PilotAnfrageZusageErgebnis.MARKE_HAT_OFFENE_EINLADUNGEN;
        }
        if (bestehendeMarke != null && !bestehendeMarkeBestaetigen) {
            return PilotAnfrageZusageErgebnis.MARKENZUORDNUNG_BESTAETIGEN;
        }

        String bestehenderOrganisationsname = findeBestehendeOrganisation(anfrage).orElse(null);
        if (bestehenderOrganisationsname != null && !gleicheOrganisationBestaetigen) {
            return PilotAnfrageZusageErgebnis.GLEICHE_ORGANISATION_BESTAETIGEN;
        }

        PilotAnfrageStatus neuerStatus = anfrage.status().vormerken();
        boolean regionFreigeschaltet = stufenPruefung.istFreigeschaltet(
                Stufe.ANGEBOT_UND_VORTEILE, anfrage.anfrage().plz());
        boolean markeHatZugang = anfrage.anfrage().sponsorArt()
                != ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt.MARKE
                || (bestehendeMarke != null && bestehendeMarke.pilotZugang());
        if (!regionFreigeschaltet || !markeHatZugang) {
            ablage.speichereEntscheid(anfrageId, neuerStatus, null, null, clock.instant());
            if (!regionFreigeschaltet && anfrage.status() != PilotAnfrageStatus.VORGEMERKT) {
                vormerkMail.publiziere(new PilotAnfrageVorgemerktEvent(
                        anfrageId, anfrage.anfrage().email(), anfrage.anfrage().organisationsName()));
            }
            return PilotAnfrageZusageErgebnis.VORGEMERKT;
        }

        Instant zusageZeitpunkt = clock.instant();
        UUID organisationId = zugang.erstelleOrganisationUndLadeEin(
                anfrage.anfrage(), benutzerId, zusageZeitpunkt,
                bestehendeMarke == null ? null : bestehendeMarke.id());
        paketEntwurf.speichereBeiZusage(
                anfrageId, organisationId, anfrage.anfrage(), zusageZeitpunkt);
        ablage.speichereEntscheid(
                anfrageId, anfrage.status().zusagen(), null, organisationId, zusageZeitpunkt);
        protokoll.protokolliere(
                benutzerId, anfrageId, PilotAnfrageStatus.ZUGESAGT,
                organisationId, bestehendeMarke != null);
        return PilotAnfrageZusageErgebnis.ZUGESAGT;
    }

    @Transactional
    public void lehneAb(UUID anfrageId, String grund, UUID benutzerId) {
        pruefeAdmin(benutzerId);
        PilotAnfrageVerwaltungView anfrage = ladeFuerEntscheid(anfrageId);
        PilotAnfrageStatus neuerStatus = anfrage.status().ablehnen(grund);
        ablage.speichereEntscheid(anfrageId, neuerStatus, grund.strip(), null, clock.instant());
        protokoll.protokolliere(benutzerId, anfrageId, neuerStatus, null, false);
    }

    @Transactional
    public void erneuereEinladung(UUID anfrageId, UUID benutzerId) {
        pruefeAdmin(benutzerId);
        PilotAnfrageVerwaltungView anfrage = ladeFuerEntscheid(anfrageId);
        if (anfrage.status() != PilotAnfrageStatus.ZUGESAGT || anfrage.organisationId() == null) {
            throw new IllegalStateException("Für diese Anfrage gibt es keine offene Einladung.");
        }
        zugang.erneuereEinladung(
                anfrage.organisationId(), anfrage.anfrage().email(), benutzerId);
    }

    private PilotAnfrageVerwaltungView ladeFuerEntscheid(UUID anfrageId) {
        return ablage.findeNachIdFuerUpdate(anfrageId)
                .orElseThrow(() -> new IllegalArgumentException("Pilot-Anfrage wurde nicht gefunden."));
    }

    private PilotAnfrageVerwaltungView ergänzeBestehendeOrganisation(PilotAnfrageVerwaltungView view) {
        PilotAnfrageVerwaltungView mitMarke = findeBestehendeMarke(view, false)
                .map(marke -> new PilotAnfrageVerwaltungView(
                        view.id(), view.anfrage(), view.status(), view.ablehnungsgrund(), view.organisationId(),
                        marke.name(), marke.hatMitglieder(), marke.hatOffeneEinladungen(),
                        view.eingeladenVonSponsorId(), view.eingeladenVonSponsorName(), view.herkunft(),
                        view.bestehendeOrganisationName()))
                .orElse(view);
        return findeBestehendeOrganisation(view)
                .map(name -> mitBestehenderOrganisation(mitMarke, name))
                .orElse(mitMarke);
    }

    private PilotAnfrageVerwaltungView mitBestehenderOrganisation(
            PilotAnfrageVerwaltungView view, String name) {
        return new PilotAnfrageVerwaltungView(
                view.id(), view.anfrage(), view.status(), view.ablehnungsgrund(), view.organisationId(),
                view.bestehendeMarkeName(), view.bestehendeMarkeHatMitglieder(),
                view.bestehendeMarkeHatOffeneEinladungen(), view.eingeladenVonSponsorId(),
                view.eingeladenVonSponsorName(), view.herkunft(), name);
    }

    private java.util.Optional<String> findeBestehendeOrganisation(PilotAnfrageVerwaltungView view) {
        if (view.organisationId() != null
                || (view.status() != PilotAnfrageStatus.NEU
                    && view.status() != PilotAnfrageStatus.VORGEMERKT)) {
            return java.util.Optional.empty();
        }
        if (view.anfrage().rolle() == PilotAnfrageRolle.SPONSOR) {
            ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt sponsorArt = view.anfrage().sponsorArt();
            if (sponsorArt != ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt.AGENTUR
                    && sponsorArt != ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt.LOKALER_PARTNER) {
                return java.util.Optional.empty();
            }
        }
        return organisationsDubletten.findeBestehendenOrganisationsnamen(
                view.anfrage().organisationsName(), view.anfrage().plz(), view.anfrage().rolle());
    }

    private java.util.Optional<PilotMarkeZugangPort.PilotMarke> findeBestehendeMarke(
            PilotAnfrageVerwaltungView view, boolean sperren) {
        if (view.anfrage().rolle() != ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle.SPONSOR
                || view.anfrage().sponsorArt()
                != ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt.MARKE) {
            return java.util.Optional.empty();
        }
        return sperren
                ? markeZugang.findeMarkeFuerUpdate(view.anfrage().organisationsName())
                : markeZugang.findeMarke(view.anfrage().organisationsName());
    }

    private void pruefeAdmin(UUID benutzerId) {
        if (benutzerId == null || !rechte.istPlattformAdmin(benutzerId)) {
            throw new PilotAnfrageZugriffVerweigertException();
        }
    }
}

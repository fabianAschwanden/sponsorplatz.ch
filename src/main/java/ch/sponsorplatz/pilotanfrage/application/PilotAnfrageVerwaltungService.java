package ch.sponsorplatz.pilotanfrage.application;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageVormerkMailPort.PilotAnfrageVorgemerktEvent;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import ch.sponsorplatz.region.application.StufenPruefung;
import ch.sponsorplatz.region.domain.Stufe;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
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
    private final StufenPruefung stufenPruefung;
    private final Clock clock;

    public PilotAnfrageVerwaltungService(
            PilotAnfrageVerwaltungAblage ablage,
            PilotAnfrageAdminRechtePort rechte,
            PilotOrganisationZugangPort zugang,
            PilotAnfrageProtokollPort protokoll,
            PilotAnfrageVormerkMailPort vormerkMail,
            PilotMarkeZugangPort markeZugang,
            StufenPruefung stufenPruefung,
            Clock clock) {
        this.ablage = ablage;
        this.rechte = rechte;
        this.zugang = zugang;
        this.protokoll = protokoll;
        this.vormerkMail = vormerkMail;
        this.markeZugang = markeZugang;
        this.stufenPruefung = stufenPruefung;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PilotAnfrageVerwaltungView> findeAlle(UUID benutzerId, PilotAnfrageStatus status) {
        pruefeAdmin(benutzerId);
        return ablage.findeAlle(status);
    }

    @Transactional
    public boolean sageZu(UUID anfrageId, UUID benutzerId) {
        pruefeAdmin(benutzerId);
        PilotAnfrageVerwaltungView anfrage = ladeFuerEntscheid(anfrageId);
        PilotAnfrageStatus neuerStatus = anfrage.status().vormerken();
        boolean regionFreigeschaltet = stufenPruefung.istFreigeschaltet(
                Stufe.ANGEBOT_UND_VORTEILE, anfrage.anfrage().plz());
        boolean markeHatZugang = anfrage.anfrage().sponsorArt()
                != ch.sponsorplatz.pilotanfrage.domain.PilotSponsorArt.MARKE
                || markeZugang.hatZugang(anfrage.anfrage());
        if (!regionFreigeschaltet || !markeHatZugang) {
            ablage.speichereEntscheid(anfrageId, neuerStatus, null, null);
            if (!regionFreigeschaltet && anfrage.status() != PilotAnfrageStatus.VORGEMERKT) {
                vormerkMail.publiziere(new PilotAnfrageVorgemerktEvent(
                        anfrageId, anfrage.anfrage().email(), anfrage.anfrage().organisationsName()));
            }
            return false;
        }

        UUID organisationId = zugang.erstelleOrganisationUndLadeEin(
                anfrage.anfrage(), benutzerId, clock.instant());
        ablage.speichereEntscheid(
                anfrageId, anfrage.status().zusagen(), null, organisationId);
        protokoll.protokolliere(benutzerId, anfrageId, PilotAnfrageStatus.ZUGESAGT);
        return true;
    }

    @Transactional
    public void lehneAb(UUID anfrageId, String grund, UUID benutzerId) {
        pruefeAdmin(benutzerId);
        PilotAnfrageVerwaltungView anfrage = ladeFuerEntscheid(anfrageId);
        PilotAnfrageStatus neuerStatus = anfrage.status().ablehnen(grund);
        ablage.speichereEntscheid(anfrageId, neuerStatus, grund.strip(), null);
        protokoll.protokolliere(benutzerId, anfrageId, neuerStatus);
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

    private void pruefeAdmin(UUID benutzerId) {
        if (benutzerId == null || !rechte.istPlattformAdmin(benutzerId)) {
            throw new PilotAnfrageZugriffVerweigertException();
        }
    }
}

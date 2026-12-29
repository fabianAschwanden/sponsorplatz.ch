package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Beitrag;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class VorteilsseiteBeitragService {

    private static final ZoneId ZEITZONE = ZoneId.of("Europe/Zurich");

    private final VorteilsseiteAblage vorteilsseiten;
    private final BeitragAblagePort beitraege;
    private final VorteilsseiteRechtePort rechte;
    private final VorteilsseiteBeitragFotoPort fotos;
    private final Clock clock;

    public VorteilsseiteBeitragService(
            VorteilsseiteAblage vorteilsseiten,
            BeitragAblagePort beitraege,
            VorteilsseiteRechtePort rechte,
            VorteilsseiteBeitragFotoPort fotos,
            Clock clock) {
        this.vorteilsseiten = vorteilsseiten;
        this.beitraege = beitraege;
        this.rechte = rechte;
        this.fotos = fotos;
        this.clock = clock;
    }

    public LocalDate heute() {
        return LocalDate.now(clock.withZone(ZEITZONE));
    }

    @Transactional(readOnly = true)
    public VorteilsseiteBeitragPflegeView pflege(String organisationsSlug, String kurzlink) {
        VorteilsseiteDaten seite = beteiligteSeite(organisationsSlug, kurzlink);
        UUID autorId = organisationsId(seite, organisationsSlug);
        List<BeitragPflegeView> eintraege = beitraege.findeFuerVorteilsseite(seite.seite().id()).stream()
                .map(beitrag -> pflegeView(beitrag, seite, autorId))
                .toList();
        return new VorteilsseiteBeitragPflegeView(eintraege, fotos.findeFotos(autorId));
    }

    @Transactional(readOnly = true)
    public Optional<BeitragPflegeView> findeZumBearbeiten(
            String organisationsSlug, String kurzlink, UUID beitragId) {
        VorteilsseiteDaten seite = beteiligteSeite(organisationsSlug, kurzlink);
        UUID autorId = organisationsId(seite, organisationsSlug);
        Beitrag beitrag = beitraege.findeNachId(beitragId)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        pruefeEigentum(beitrag, seite, autorId);
        return Optional.of(pflegeView(beitrag, seite, autorId));
    }

    @Transactional
    public UUID speichere(
            String organisationsSlug,
            String kurzlink,
            UUID beitragId,
            BeitragEingabe eingabe,
            BeitragFotoUpload upload) {
        VorteilsseiteDaten seite = beteiligteSeite(organisationsSlug, kurzlink);
        UUID autorId = organisationsId(seite, organisationsSlug);
        Beitrag bisher = beitragId == null
                ? null
                : beitraege.findeNachId(beitragId).orElseThrow(VorteilsseiteNichtGefundenException::new);
        if (bisher != null) {
            pruefeEigentum(bisher, seite, autorId);
        }
        if (upload != null && eingabe.fotoId() != null) {
            throw new IllegalArgumentException("Wähle ein gespeichertes Foto oder lade eines hoch.");
        }

        LocalDate datum = eingabe.datum() == null
                ? LocalDate.now(clock.withZone(ZEITZONE))
                : eingabe.datum();
        UUID fotoId = eingabe.fotoId();
        if (fotoId != null && !fotos.gehoertZuOrganisation(autorId, fotoId)) {
            throw new VorteilsseiteNichtGefundenException();
        }
        UUID id = bisher == null ? UUID.randomUUID() : bisher.id();
        var erstelltAm = bisher == null ? clock.instant() : bisher.erstelltAm();
        var kandidatFotoId = upload == null ? fotoId : UUID.randomUUID();
        new Beitrag(
                id, seite.seite().id(), autorId, eingabe.titel(), eingabe.text(), datum,
                kandidatFotoId, eingabe.fotoAlternativtext(), erstelltAm, clock.instant());

        if (upload != null) {
            fotoId = fotos.speichereFoto(
                    autorId, upload.dateiname(), upload.contentType(), upload.inhalt());
        }
        Beitrag beitrag = new Beitrag(
                id, seite.seite().id(), autorId, eingabe.titel(), eingabe.text(), datum,
                fotoId, eingabe.fotoAlternativtext(), erstelltAm, clock.instant());
        beitraege.speichere(beitrag);
        return id;
    }

    @Transactional
    public void entferne(String organisationsSlug, String kurzlink, UUID beitragId) {
        VorteilsseiteDaten seite = beteiligteSeite(organisationsSlug, kurzlink);
        UUID autorId = organisationsId(seite, organisationsSlug);
        Beitrag beitrag = beitraege.findeNachId(beitragId)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        pruefeEigentum(beitrag, seite, autorId);
        beitraege.entferne(beitragId);
    }

    @Transactional(readOnly = true)
    public List<BeitragView> oeffentlicheBeitraege(String kurzlink) {
        Optional<VorteilsseiteDaten> option = vorteilsseiten.findeNachKurzlink(kurzlink);
        if (option.isEmpty() || !istOeffentlich(option.get())) {
            return List.of();
        }
        VorteilsseiteDaten seite = option.get();
        return Beitrag.neuesteDrei(beitraege.findeFuerVorteilsseite(seite.seite().id())).stream()
                .map(beitrag -> new BeitragView(
                        beitrag.autorOrganisationId().equals(seite.seite().vereinId())
                                ? seite.vereinName()
                                : seite.seite().oeffentlichePartnerinAnzeige(seite.partnerName()),
                        beitrag.autorOrganisationId().equals(seite.seite().vereinId()),
                        beitrag.titel(),
                        beitrag.text(),
                        beitrag.datum(),
                        beitrag.fotoId() == null ? null : "/medien/" + beitrag.fotoId(),
                        beitrag.fotoAlternativtext()))
                .toList();
    }

    private VorteilsseiteDaten beteiligteSeite(String slug, String kurzlink) {
        VorteilsseiteDaten seite = vorteilsseiten.findeNachKurzlink(kurzlink)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        UUID organisationId = seite.seite().vereinId();
        if (!seite.vereinSlug().equals(slug)) {
            if (!seite.partnerSlug().equals(slug)) {
                throw new VorteilsseiteNichtGefundenException();
            }
            organisationId = seite.seite().partnerId();
        }
        if (!rechte.kannOrganisationBearbeiten(organisationId)) {
            throw new VorteilsseiteZugriffVerweigertException();
        }
        return seite;
    }

    private static UUID organisationsId(VorteilsseiteDaten seite, String slug) {
        if (seite.vereinSlug().equals(slug)) {
            return seite.seite().vereinId();
        }
        if (seite.partnerSlug().equals(slug)) {
            return seite.seite().partnerId();
        }
        throw new VorteilsseiteNichtGefundenException();
    }

    private static void pruefeEigentum(Beitrag beitrag, VorteilsseiteDaten seite, UUID autorId) {
        if (!beitrag.vorteilsseiteId().equals(seite.seite().id())
                || !beitrag.autorOrganisationId().equals(autorId)) {
            throw new VorteilsseiteNichtGefundenException();
        }
    }

    private static BeitragPflegeView pflegeView(Beitrag beitrag, VorteilsseiteDaten seite, UUID eigeneOrganisation) {
        boolean verein = beitrag.autorOrganisationId().equals(seite.seite().vereinId());
        return new BeitragPflegeView(
                beitrag.id(),
                verein ? seite.vereinName() : seite.partnerName(),
                beitrag.autorOrganisationId().equals(eigeneOrganisation),
                beitrag.titel(),
                beitrag.text(),
                beitrag.datum(),
                beitrag.fotoId(),
                beitrag.fotoId() == null ? null : "/medien/" + beitrag.fotoId(),
                beitrag.fotoAlternativtext());
    }

    private static boolean istOeffentlich(VorteilsseiteDaten seite) {
        return seite.seite().status() == VorteilsseiteStatus.FREIGEGEBEN
                && seite.vereinOeffentlichSichtbar()
                && seite.partnerOeffentlichSichtbar();
    }
}

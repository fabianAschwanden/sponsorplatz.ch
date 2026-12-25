package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.Partnerbetrieb;
import ch.sponsorplatz.vorteilsseite.domain.VorteilsseiteStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class VorteilsseitePartnerbetriebService {

    private final VorteilsseiteAblage seiten;
    private final PartnerbetriebAblagePort partnerbetriebe;
    private final VorteilsseiteRechtePort rechte;
    private final VorteilsseiteLokalerPartnerPort lokalePartner;
    private final VorteilsseiteProtokollPort protokoll;

    public VorteilsseitePartnerbetriebService(
            VorteilsseiteAblage seiten,
            PartnerbetriebAblagePort partnerbetriebe,
            VorteilsseiteRechtePort rechte,
            VorteilsseiteLokalerPartnerPort lokalePartner,
            VorteilsseiteProtokollPort protokoll) {
        this.seiten = seiten;
        this.partnerbetriebe = partnerbetriebe;
        this.rechte = rechte;
        this.lokalePartner = lokalePartner;
        this.protokoll = protokoll;
    }

    @Transactional(readOnly = true)
    public VorteilsseitePartnerbetriebPflegeView pflege(String organisationsSlug, String kurzlink) {
        VorteilsseiteDaten seite = beteiligteSeite(organisationsSlug, kurzlink);
        return new VorteilsseitePartnerbetriebPflegeView(
                sortiere(partnerbetriebe.findeFuerVorteilsseite(seite.seite().id())).stream()
                        .map(VorteilsseitePartnerbetriebService::alsView)
                        .toList(),
                lokalePartner.findeGeprueftePartner());
    }

    @Transactional(readOnly = true)
    public Optional<PartnerbetriebView> findeZumBearbeiten(
            String organisationsSlug, String kurzlink, UUID partnerbetriebId) {
        VorteilsseiteDaten seite = beteiligteSeite(organisationsSlug, kurzlink);
        return partnerbetriebe.findeNachId(partnerbetriebId)
                .filter(partnerbetrieb -> partnerbetrieb.vorteilsseiteId().equals(seite.seite().id()))
                .map(VorteilsseitePartnerbetriebService::alsView);
    }

    @Transactional
    public UUID speichere(
            String organisationsSlug,
            String kurzlink,
            UUID partnerbetriebId,
            PartnerbetriebEingabe eingabe,
            UUID benutzerId) {
        VorteilsseiteDaten seite = beteiligteSeite(organisationsSlug, kurzlink);
        if (eingabe.organisationId() != null
                && lokalePartner.findeGeprueftenPartner(eingabe.organisationId()).isEmpty()) {
            throw new PartnerbetriebOrganisationNichtGeprueftException();
        }
        Partnerbetrieb bisher = partnerbetriebId == null
                ? null
                : findeFuerSeite(seite, partnerbetriebId);
        UUID id = bisher == null ? UUID.randomUUID() : bisher.id();
        Partnerbetrieb neu = new Partnerbetrieb(
                id,
                seite.seite().id(),
                eingabe.name(),
                eingabe.ort(),
                eingabe.vorteil(),
                eingabe.link(),
                eingabe.organisationId());
        if (neu.equals(bisher)) {
            return id;
        }
        partnerbetriebe.speichere(neu);
        aktualisiereFreigabe(seite, benutzerId);
        return id;
    }

    @Transactional
    public void entferne(
            String organisationsSlug, String kurzlink, UUID partnerbetriebId, UUID benutzerId) {
        VorteilsseiteDaten seite = beteiligteSeite(organisationsSlug, kurzlink);
        findeFuerSeite(seite, partnerbetriebId);
        partnerbetriebe.entferne(partnerbetriebId);
        aktualisiereFreigabe(seite, benutzerId);
    }

    @Transactional(readOnly = true)
    public List<PartnerbetriebView> oeffentlichePartnerbetriebe(String kurzlink) {
        Optional<VorteilsseiteDaten> option = seiten.findeNachKurzlink(kurzlink);
        if (option.isEmpty() || !istOeffentlich(option.get())) {
            return List.of();
        }
        return sortiere(partnerbetriebe.findeFuerVorteilsseite(option.get().seite().id())).stream()
                .map(VorteilsseitePartnerbetriebService::alsView)
                .toList();
    }

    private VorteilsseiteDaten beteiligteSeite(String slug, String kurzlink) {
        VorteilsseiteDaten daten = seiten.findeNachKurzlink(kurzlink)
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        UUID organisationId;
        if (daten.vereinSlug().equals(slug)) {
            organisationId = daten.seite().vereinId();
        } else if (daten.partnerSlug().equals(slug)) {
            organisationId = daten.seite().partnerId();
        } else {
            throw new VorteilsseiteNichtGefundenException();
        }
        if (!rechte.kannOrganisationBearbeiten(organisationId)) {
            throw new VorteilsseiteZugriffVerweigertException();
        }
        return daten;
    }

    private Partnerbetrieb findeFuerSeite(VorteilsseiteDaten seite, UUID partnerbetriebId) {
        return partnerbetriebe.findeNachId(partnerbetriebId)
                .filter(partnerbetrieb -> partnerbetrieb.vorteilsseiteId().equals(seite.seite().id()))
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
    }

    private void aktualisiereFreigabe(VorteilsseiteDaten daten, UUID benutzerId) {
        var seite = daten.seite().mitInhalt(
                daten.seite().partnerinMitNamen(),
                daten.seite().einloesenSchritte(),
                daten.seite().vorteile());
        seiten.speichere(seite);
        protokoll.protokolliere(
                benutzerId, seite.id(), null, VorteilsseiteProtokollAktion.SEITENINHALT_GEAENDERT);
    }

    private static List<Partnerbetrieb> sortiere(List<Partnerbetrieb> eintraege) {
        Collator collator = Collator.getInstance(Locale.forLanguageTag("de-CH"));
        Comparator<Partnerbetrieb> reihenfolge = (links, rechts) -> {
            int vergleich = collator.compare(links.name(), rechts.name());
            return vergleich == 0 ? links.id().compareTo(rechts.id()) : vergleich;
        };
        return eintraege.stream().sorted(reihenfolge).toList();
    }

    private static PartnerbetriebView alsView(Partnerbetrieb partnerbetrieb) {
        return new PartnerbetriebView(
                partnerbetrieb.id(),
                partnerbetrieb.name(),
                partnerbetrieb.ort(),
                partnerbetrieb.vorteil(),
                partnerbetrieb.link(),
                partnerbetrieb.organisationId());
    }

    private static boolean istOeffentlich(VorteilsseiteDaten daten) {
        return daten.seite().status() == VorteilsseiteStatus.FREIGEGEBEN
                && daten.vereinOeffentlichSichtbar()
                && daten.partnerOeffentlichSichtbar();
    }
}

package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import ch.sponsorplatz.gegenleistung.application.GegenleistungView;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.OrgStatus;
import ch.sponsorplatz.organisation.OrgTyp;
import ch.sponsorplatz.organisation.Rolle;
import ch.sponsorplatz.organisation.VereinsSportart;
import ch.sponsorplatz.region.application.RegionView;
import ch.sponsorplatz.region.application.StufenPruefung;
import ch.sponsorplatz.region.domain.PlzBereich;
import ch.sponsorplatz.region.domain.Stufe;
import ch.sponsorplatz.shared.exception.NotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class PaketsucheService {

    private static final int SEITENGROESSE = 20;
    private static final int AKTIVIERBARKEIT_BATCHGROESSE = 1_000;
    private static final int MAX_SEITE = 10_000;
    private static final Set<Rolle> SPONSORROLLEN = Set.of(Rolle.ORG_OWNER, Rolle.ORG_EDITOR, Rolle.ORG_VIEWER);

    private final SponsoringPaketRepository pakete;
    private final MitgliedschaftRepository mitgliedschaften;
    private final StufenPruefung stufenPruefung;
    private final GegenleistungPaketAnwendung gegenleistungen;
    private final SuchbegriffParser parser;

    public PaketsucheService(
            SponsoringPaketRepository pakete,
            MitgliedschaftRepository mitgliedschaften,
            StufenPruefung stufenPruefung,
            GegenleistungPaketAnwendung gegenleistungen,
            SuchbegriffParser parser) {
        this.pakete = pakete;
        this.mitgliedschaften = mitgliedschaften;
        this.stufenPruefung = stufenPruefung;
        this.gegenleistungen = gegenleistungen;
        this.parser = parser;
    }

    public PaketsucheSeite suche(
            String email,
            String suchbegriff,
            String regionCode,
            VereinsSportart sportart,
            boolean nurAktivierbare,
            int seite) {
        pruefeSponsorzugriff(email);
        pruefeSuchbegriff(suchbegriff);
        if (seite < 0 || seite > MAX_SEITE) {
            throw new IllegalArgumentException("Die gewählte Ergebnisseite ist ungültig.");
        }

        List<RegionView> regionen = stufenPruefung.findeFreigeschalteteRegionen(Stufe.FINDEN_UND_ZUSAGEN);
        List<RegionView> erlaubteRegionen = regionenFuerSuche(regionen, regionCode);
        SuchbegriffParser.Ergebnis erkennung = parser.parse(suchbegriff);
        Set<String> postleitzahlen = freigeschaltetePostleitzahlen(erkennung.postleitzahlen(), regionen);
        List<PlzBereich> bereiche = erlaubteRegionen.stream()
                .flatMap(region -> region.plzBereiche().stream())
                .toList();
        VereinsSportart effektiveSportart = sportart != null ? sportart : erkennung.sportart();

        Specification<SponsoringPaket> spezifikation = PaketsucheSpezifikation.mitFiltern(
                        bereiche,
                        postleitzahlen,
                        effektiveSportart,
                        erkennung.freitext());

        List<SponsoringPaket> paketTreffer;
        long anzahlTreffer;
        if (nurAktivierbare) {
            Suchergebnis suchergebnis = findeAktivierbareTreffer(spezifikation, seite);
            paketTreffer = suchergebnis.treffer();
            anzahlTreffer = suchergebnis.anzahlTreffer();
        } else {
            Page<SponsoringPaket> paketSeite = pakete.findAll(
                    spezifikation,
                    PageRequest.of(seite, SEITENGROESSE, Sort.by(Sort.Direction.DESC, "createdAt")));
            paketTreffer = paketSeite.getContent();
            anzahlTreffer = paketSeite.getTotalElements();
        }

        List<UUID> paketIds = paketTreffer.stream().map(SponsoringPaket::getId).toList();
        Map<UUID, List<GegenleistungView>> aktiveGegenleistungen = gegenleistungen.findeAktiveNachPaketen(paketIds);
        List<PaketsucheTreffer> treffer = paketTreffer.stream()
                .map(paket -> treffer(paket, erlaubteRegionen, aktiveGegenleistungen))
                .toList();
        List<PaketsucheFilterChip> filter = erkennteFilter(erkennung, sportart);
        int anzahlSeiten = anzahlTreffer == 0
                ? 0
                : Math.toIntExact((anzahlTreffer - 1) / SEITENGROESSE + 1);

        return new PaketsucheSeite(
                treffer,
                regionen,
                filter,
                suchbegriff,
                regionCode,
                effektiveSportart,
                nurAktivierbare,
                seite,
                anzahlSeiten,
                anzahlTreffer);
    }

    private Suchergebnis findeAktivierbareTreffer(
            Specification<SponsoringPaket> spezifikation, int seite) {
        PageRequest ersteAnfrage = PageRequest.of(
                0, AKTIVIERBARKEIT_BATCHGROESSE, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SponsoringPaket> kandidaten = pakete.findAll(spezifikation, ersteAnfrage);
        List<SponsoringPaket> treffer = new ArrayList<>(SEITENGROESSE);
        long versatz = (long) seite * SEITENGROESSE;
        long anzahlTreffer = 0;

        for (int kandidatSeite = 0; kandidatSeite < kandidaten.getTotalPages(); kandidatSeite++) {
            if (kandidatSeite > 0) {
                kandidaten = pakete.findAll(
                        spezifikation,
                        PageRequest.of(kandidatSeite, AKTIVIERBARKEIT_BATCHGROESSE,
                                Sort.by(Sort.Direction.DESC, "createdAt")));
            }
            List<SponsoringPaket> paketKandidaten = kandidaten.getContent();
            Set<UUID> aktivierbare = gegenleistungen.findeAktivierbarePaketIds(
                    paketKandidaten.stream().map(SponsoringPaket::getId).toList());
            for (SponsoringPaket kandidat : paketKandidaten) {
                if (!aktivierbare.contains(kandidat.getId())) {
                    continue;
                }
                if (anzahlTreffer >= versatz && treffer.size() < SEITENGROESSE) {
                    treffer.add(kandidat);
                }
                anzahlTreffer++;
            }
        }
        return new Suchergebnis(treffer, anzahlTreffer);
    }

    private void pruefeSponsorzugriff(String email) {
        if (email == null || !mitgliedschaften.existsInSichtbarerSponsorOrg(
                email.toLowerCase(Locale.ROOT).trim(), SPONSORROLLEN, OrgTyp.UNTERNEHMEN, OrgStatus.SICHTBAR)) {
            throw new AccessDeniedException("Die Paketsuche ist geprüften Sponsoren vorbehalten.");
        }
    }

    private void pruefeSuchbegriff(String suchbegriff) {
        if (suchbegriff != null && suchbegriff.length() > 200) {
            throw new IllegalArgumentException("Der Suchtext darf höchstens 200 Zeichen lang sein.");
        }
    }

    private List<RegionView> regionenFuerSuche(List<RegionView> regionen, String regionCode) {
        if (regionCode == null || regionCode.isBlank()) {
            return regionen;
        }
        return regionen.stream()
                .filter(region -> region.code().equalsIgnoreCase(regionCode))
                .findFirst()
                .map(List::of)
                .orElseThrow(() -> new NotFoundException("Die Region ist für die Suche nicht freigeschaltet."));
    }

    private Set<String> freigeschaltetePostleitzahlen(
            Set<String> erkanntePostleitzahlen, List<RegionView> regionen) {
        if (erkanntePostleitzahlen.isEmpty()) {
            return Set.of();
        }
        Set<String> freigegeben = erkanntePostleitzahlen.stream()
                .filter(plz -> regionen.stream().anyMatch(region -> liegtInRegion(plz, region)))
                .collect(Collectors.toUnmodifiableSet());
        if (freigegeben.isEmpty()) {
            throw new NotFoundException("Die Region für diesen Ort ist nicht für die Suche freigeschaltet.");
        }
        return freigegeben;
    }

    private PaketsucheTreffer treffer(
            SponsoringPaket paket,
            List<RegionView> regionen,
            Map<UUID, List<GegenleistungView>> aktiveGegenleistungen) {
        Projekt projekt = paket.getProjekt();
        var verein = projekt.getOrg();
        String regionName = regionen.stream()
                .filter(region -> liegtInRegion(verein.getPostleitzahl(), region))
                .map(RegionView::name)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Ein Suchtreffer liegt ausserhalb einer freigeschalteten Region."));
        return new PaketsucheTreffer(
                paket.getName(),
                projekt.getName(),
                projekt.getSlug(),
                verein.getName(),
                verein.getSlug(),
                regionName,
                aktiveGegenleistungen.getOrDefault(paket.getId(), List.of()));
    }

    private boolean liegtInRegion(String plz, RegionView region) {
        if (plz == null || !plz.matches("[1-9][0-9]{3}")) {
            return false;
        }
        int zahl = Integer.parseInt(plz);
        return region.plzBereiche().stream().anyMatch(bereich -> bereich.enthaelt(zahl));
    }

    private List<PaketsucheFilterChip> erkennteFilter(
            SuchbegriffParser.Ergebnis erkennung,
            VereinsSportart expliziteSportart) {
        return erkennung.filter().stream()
                .filter(filter -> filter.art() != SuchbegriffParser.Art.SPORTART
                        || expliziteSportart == null
                        || expliziteSportart.name().equals(filter.wert()))
                .map(filter -> new PaketsucheFilterChip(
                        filter.art() == SuchbegriffParser.Art.SPORTART
                                ? VereinsSportart.valueOf(filter.wert()) : null,
                        filter.art() == SuchbegriffParser.Art.ORT ? filter.wert() : null,
                        erkennung.suchbegriffOhne(filter)))
                .toList();
    }

    private record Suchergebnis(List<SponsoringPaket> treffer, long anzahlTreffer) {
    }
}

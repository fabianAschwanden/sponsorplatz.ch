package ch.sponsorplatz.engagement.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AgenturMarkeService {

    private static final String OHNE_MARKTGEBIET = "ohne-marktgebiet";

    private final AgenturMarkeAblage ablage;
    private final CockpitLeadPort kontakte;

    public AgenturMarkeService(AgenturMarkeAblage ablage, CockpitLeadPort kontakte) {
        this.ablage = ablage;
        this.kontakte = kontakte;
    }

    public Optional<AgenturMarkeUebersicht> findeAgentur(String slug, String email, boolean kontakteAktiv) {
        Optional<AgenturMarkeAblage.OrganisationDaten> agentur = ablage.findeOrganisation(slug)
                .filter(AgenturMarkeAblage.OrganisationDaten::agentur);
        if (agentur.isEmpty() || !ablage.istDirektesMitglied(email, agentur.get().id())) {
            return Optional.empty();
        }
        AgenturMarkeAblage.OrganisationDaten daten = agentur.get();
        return Optional.of(new AgenturMarkeUebersicht(daten.slug(), daten.name(), kontakteAktiv));
    }

    public boolean istMarke(String slug) {
        return ablage.findeOrganisation(slug)
                .map(AgenturMarkeAblage.OrganisationDaten::marke)
                .orElse(false);
    }

    public Optional<MarkeCockpitAnsicht> findeMarkenCockpit(
            String slug, String email, boolean kontakteAktiv) {
        Optional<AgenturMarkeAblage.OrganisationDaten> marke = ablage.findeOrganisation(slug)
                .filter(AgenturMarkeAblage.OrganisationDaten::marke);
        if (marke.isEmpty() || !ablage.istMitgliedInHierarchie(email, marke.get().id())) {
            return Optional.empty();
        }

        AgenturMarkeAblage.OrganisationDaten markeDaten = marke.get();
        List<AgenturMarkeAblage.AgenturDaten> agenturen =
                ablage.findeAgenturenFuerMarke(markeDaten.id());
        List<UUID> agenturIds = agenturen.stream()
                .map(AgenturMarkeAblage.AgenturDaten::id)
                .distinct()
                .toList();
        Map<UUID, AgenturMarkeKennzahlen> kennzahlen = findeKennzahlen(agenturIds, kontakteAktiv);
        List<AgenturMarkeAgentur> agenturAnsichten = agenturen.stream()
                .map(agentur -> new AgenturMarkeAgentur(
                        agentur.slug(), agentur.name(),
                        kennzahlen.getOrDefault(agentur.id(), AgenturMarkeKennzahlen.leer())))
                .toList();

        return Optional.of(new MarkeCockpitAnsicht(
                markeDaten.slug(),
                markeDaten.name(),
                agenturAnsichten,
                gruppiereNachMarktgebiet(agenturen, kennzahlen),
                agenturAnsichten.stream()
                        .map(AgenturMarkeAgentur::kennzahlen)
                        .reduce(AgenturMarkeKennzahlen.leer(), AgenturMarkeKennzahlen::addiere),
                kontakteAktiv));
    }

    private Map<UUID, AgenturMarkeKennzahlen> findeKennzahlen(List<UUID> agenturIds, boolean kontakteAktiv) {
        if (agenturIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, AgenturMarkeKennzahlen> ergebnis = new HashMap<>();
        for (AgenturMarkeAblage.EngagementKennzahlen zahlen : ablage.findeEngagementKennzahlen(agenturIds)) {
            ergebnis.put(zahlen.agenturId(), new AgenturMarkeKennzahlen(
                    zahlen.betragChf(), zahlen.engagemente(), 0, 0, 0));
        }
        if (kontakteAktiv) {
            for (CockpitAgenturKontaktzahlen zahlen : kontakte.findeKontaktzahlenFuerAgenturen(agenturIds)) {
                AgenturMarkeKennzahlen bisher = ergebnis.getOrDefault(
                        zahlen.agenturId(), AgenturMarkeKennzahlen.leer());
                ergebnis.put(zahlen.agenturId(), new AgenturMarkeKennzahlen(
                        bisher.betragChf(), bisher.engagemente(),
                        zahlen.kontakte(), zahlen.beratungen(), zahlen.kunden()));
            }
        }
        return ergebnis;
    }

    private List<AgenturMarkeMarktgebiet> gruppiereNachMarktgebiet(
            List<AgenturMarkeAblage.AgenturDaten> agenturen,
            Map<UUID, AgenturMarkeKennzahlen> kennzahlen) {
        Map<String, MarktgebietBuilder> gruppen = new LinkedHashMap<>();
        for (AgenturMarkeAblage.AgenturDaten agentur : agenturen) {
            AgenturMarkeAgentur ansicht = new AgenturMarkeAgentur(
                    agentur.slug(), agentur.name(),
                    kennzahlen.getOrDefault(agentur.id(), AgenturMarkeKennzahlen.leer()));
            if (agentur.marktgebiete().isEmpty()) {
                gruppen.computeIfAbsent(OHNE_MARKTGEBIET, key -> new MarktgebietBuilder("")).fuegeHinzu(ansicht);
                continue;
            }
            for (AgenturMarkeAblage.MarktgebietDaten marktgebiet : agentur.marktgebiete()) {
                gruppen.computeIfAbsent(
                        marktgebiet.id().toString(), key -> new MarktgebietBuilder(marktgebiet.name()))
                        .fuegeHinzu(ansicht);
            }
        }
        return gruppen.values().stream()
                .map(MarktgebietBuilder::zuAnsicht)
                .sorted(Comparator.comparing(AgenturMarkeMarktgebiet::name))
                .toList();
    }

    private static final class MarktgebietBuilder {
        private final String name;
        private final List<AgenturMarkeAgentur> agenturen = new ArrayList<>();
        private AgenturMarkeKennzahlen summe = AgenturMarkeKennzahlen.leer();

        MarktgebietBuilder(String name) {
            this.name = name;
        }

        void fuegeHinzu(AgenturMarkeAgentur agentur) {
            agenturen.add(agentur);
            summe = summe.addiere(agentur.kennzahlen());
        }

        AgenturMarkeMarktgebiet zuAnsicht() {
            return new AgenturMarkeMarktgebiet(name, agenturen, summe);
        }
    }
}

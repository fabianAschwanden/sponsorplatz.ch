package ch.sponsorplatz.pilotanfrage.adapter.out.persistenz;

import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportAblage;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageImportDatensatz;
import ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Repository
public class PilotAnfrageImportJpaAdapter implements PilotAnfrageImportAblage {

    private static final String HERKUNFT = "HOSTPOINT";
    private final PilotAnfrageRepository anfragen;
    private final EinwilligungRepository einwilligungen;

    public PilotAnfrageImportJpaAdapter(
            PilotAnfrageRepository anfragen,
            EinwilligungRepository einwilligungen) {
        this.anfragen = anfragen;
        this.einwilligungen = einwilligungen;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> findeDoppelteQuellIds(List<PilotAnfrageImportDatensatz> datensaetze) {
        if (datensaetze.isEmpty()) {
            return Set.of();
        }
        Set<String> quellIds = datensaetze.stream()
                .map(PilotAnfrageImportDatensatz::quellId)
                .collect(java.util.stream.Collectors.toSet());
        Set<String> doppelteIds = new HashSet<>();
        anfragen.findByHerkunftAndHerkunftIdIn(HERKUNFT, quellIds)
                .forEach(entity -> doppelteIds.add(entity.getHerkunftId()));

        Set<String> emails = datensaetze.stream()
                .map(datensatz -> normalisiere(datensatz.anfrage().email()))
                .collect(java.util.stream.Collectors.toSet());
        Set<String> organisationsNamen = datensaetze.stream()
                .map(datensatz -> normalisiere(datensatz.anfrage().organisationsName()))
                .collect(java.util.stream.Collectors.toSet());
        Set<ch.sponsorplatz.pilotanfrage.domain.PilotAnfrageRolle> rollen = datensaetze.stream()
                .map(datensatz -> datensatz.anfrage().rolle())
                .collect(java.util.stream.Collectors.toSet());
        Set<String> vorhandeneSchluessel = anfragen.findeMoeglicheDubletten(emails, organisationsNamen, rollen)
                .stream()
                .map(entity -> schluessel(
                        entity.getEmail(), entity.getOrganisationsName(), entity.getRolle().name()))
                .collect(java.util.stream.Collectors.toSet());
        for (PilotAnfrageImportDatensatz datensatz : datensaetze) {
            var anfrage = datensatz.anfrage();
            if (vorhandeneSchluessel.contains(schluessel(
                    anfrage.email(), anfrage.organisationsName(), anfrage.rolle().name()))) {
                doppelteIds.add(datensatz.quellId());
            }
        }
        return Set.copyOf(doppelteIds);
    }

    @Override
    @Transactional
    public void speichereAlle(List<PilotAnfrageImportDatensatz> datensaetze) {
        for (PilotAnfrageImportDatensatz datensatz : datensaetze) {
            PilotAnfrageEntity anfrage = anfragen.saveAndFlush(new PilotAnfrageEntity(datensatz.anfrage()));
            anfrage.setAnfangsstatus(PilotAnfrageStatus.NEU);
            anfrage.setHerkunft(HERKUNFT, datensatz.quellId());
            EinwilligungEntity einwilligung =
                    einwilligungen.saveAndFlush(new EinwilligungEntity(anfrage.getId(), datensatz.einwilligung()));
            anfrage.setEinwilligungId(einwilligung.getId());
            anfragen.saveAndFlush(anfrage);
        }
    }

    private String schluessel(String email, String organisationsName, String rolle) {
        return normalisiere(email) + "\u0000" + normalisiere(organisationsName) + "\u0000" + rolle;
    }

    private String normalisiere(String wert) {
        return wert == null ? "" : wert.strip().toLowerCase(Locale.ROOT);
    }
}

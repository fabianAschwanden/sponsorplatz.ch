package ch.sponsorplatz.engagement.adapter.out.persistenz;

import ch.sponsorplatz.benachrichtigung.Benachrichtigung;
import ch.sponsorplatz.benachrichtigung.BenachrichtigungRepository;
import ch.sponsorplatz.benachrichtigung.BenachrichtigungTyp;
import ch.sponsorplatz.benutzer.AppUser;
import ch.sponsorplatz.engagement.application.EngagementErinnerung;
import ch.sponsorplatz.engagement.application.EngagementErinnerungAblage;
import ch.sponsorplatz.engagement.application.EngagementErinnerungEmpfaengerPort;
import ch.sponsorplatz.engagement.application.ErinnerungEmpfaenger;
import ch.sponsorplatz.organisation.Mitgliedschaft;
import ch.sponsorplatz.organisation.MitgliedschaftRepository;
import ch.sponsorplatz.organisation.Rolle;
import jakarta.persistence.EntityManager;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public class EngagementErinnerungJpaAdapter
        implements EngagementErinnerungAblage, EngagementErinnerungEmpfaengerPort {

    private static final Set<Rolle> BEARBEITUNGSROLLEN = Set.of(Rolle.ORG_OWNER, Rolle.ORG_EDITOR);
    private static final DateTimeFormatter DATUM_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final EngagementRepository engagementRepository;
    private final MitgliedschaftRepository mitgliedschaftRepository;
    private final BenachrichtigungRepository benachrichtigungRepository;
    private final EntityManager entityManager;
    private final MessageSource messageSource;

    public EngagementErinnerungJpaAdapter(
            EngagementRepository engagementRepository,
            MitgliedschaftRepository mitgliedschaftRepository,
            BenachrichtigungRepository benachrichtigungRepository,
            EntityManager entityManager,
            MessageSource messageSource) {
        this.engagementRepository = engagementRepository;
        this.mitgliedschaftRepository = mitgliedschaftRepository;
        this.benachrichtigungRepository = benachrichtigungRepository;
        this.entityManager = entityManager;
        this.messageSource = messageSource;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngagementErinnerung> findeFaellige(LocalDate heute, LocalDate spaetestens) {
        return engagementRepository.findeFaelligeErinnerungen(heute, spaetestens);
    }

    @Override
    @Transactional
    public boolean benachrichtigeEinmal(EngagementErinnerung engagement, String link, Instant zeitpunkt) {
        if (engagementRepository.markiereBenachrichtigungGesendet(engagement.engagementId(), zeitpunkt) == 0) {
            return false;
        }

        for (Mitgliedschaft mitgliedschaft : mitgliedschaftRepository.findByOrgId(engagement.sponsorId())) {
            AppUser user = mitgliedschaft.getUser();
            if (!BEARBEITUNGSROLLEN.contains(mitgliedschaft.getRolle()) || !user.isAktiv()) {
                continue;
            }

            Locale locale = locale(user.getSprache());
            Benachrichtigung benachrichtigung = new Benachrichtigung();
            benachrichtigung.setEmpfaenger(user);
            benachrichtigung.setTyp(BenachrichtigungTyp.SYSTEM);
            benachrichtigung.setTitel(messageSource.getMessage(
                    "engagement.erinnerung.titel", null, locale));
            benachrichtigung.setText(messageSource.getMessage(
                    "engagement.erinnerung.text",
                    new Object[]{engagement.vereinName(), engagement.laufzeitBis().format(DATUM_FORMAT)},
                    locale));
            benachrichtigung.setLink(link);
            benachrichtigungRepository.save(benachrichtigung);
        }
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ErinnerungEmpfaenger> findeBearbeitungsberechtigte(UUID sponsorId) {
        return mitgliedschaftRepository.findByOrgId(sponsorId).stream()
                .filter(m -> BEARBEITUNGSROLLEN.contains(m.getRolle()))
                .map(Mitgliedschaft::getUser)
                .filter(AppUser::isAktiv)
                .filter(user -> user.getEmail() != null && !user.getEmail().isBlank())
                .map(user -> new ErinnerungEmpfaenger(user.getId(), user.getEmail(), user.getSprache()))
                .toList();
    }

    @Override
    @Transactional
    public Optional<UUID> reserviereMailVersand(
            UUID engagementId, UUID token, Instant jetzt, Instant reserviertBis) {
        int aktualisiert = engagementRepository.reserviereErinnerungsmail(
                engagementId, token, jetzt, reserviertBis);
        return aktualisiert == 1 ? Optional.of(token) : Optional.empty();
    }

    @Override
    @Transactional
    public boolean markiereMailGesendet(UUID engagementId, UUID token, Instant zeitpunkt) {
        return engagementRepository.markiereErinnerungsmailGesendet(engagementId, token, zeitpunkt) == 1;
    }

    @Override
    @Transactional
    public void loeseMailReservierung(UUID engagementId, UUID token) {
        engagementRepository.loeseErinnerungsmailReservierung(engagementId, token);
    }

    private static Locale locale(String sprache) {
        if (sprache == null || sprache.isBlank()) {
            return Locale.forLanguageTag("de-CH");
        }
        String tag = sprache.replace('_', '-');
        Locale locale = Locale.forLanguageTag(tag);
        return Set.of("de", "fr", "it", "en").contains(locale.getLanguage())
                ? locale : Locale.forLanguageTag("de-CH");
    }
}

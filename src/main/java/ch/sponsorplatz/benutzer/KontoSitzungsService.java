package ch.sponsorplatz.benutzer;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

@Service
public class KontoSitzungsService {

    private final SessionRegistry sessionRegistry;

    public KontoSitzungsService(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    public void beendeOffeneSitzungen(String email) {
        for (Object principal : sessionRegistry.getAllPrincipals()) {
            String sitzungsEmail = switch (principal) {
                case UserDetails details -> details.getUsername();
                case OAuth2User oauth2User -> oauth2User.getName();
                default -> null;
            };
            if (sitzungsEmail != null && sitzungsEmail.equalsIgnoreCase(email)) {
                for (SessionInformation sitzung : sessionRegistry.getAllSessions(principal, false)) {
                    sitzung.expireNow();
                }
            }
        }
    }
}

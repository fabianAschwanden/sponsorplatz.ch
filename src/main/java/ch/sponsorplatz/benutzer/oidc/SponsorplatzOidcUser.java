package ch.sponsorplatz.benutzer.oidc;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.util.Collection;
import java.util.Objects;

/**
 * OIDC-Principal mit der in Sponsorplatz gespeicherten Kontoadresse als Name.
 */
public final class SponsorplatzOidcUser extends DefaultOidcUser {

    private static final long serialVersionUID = 1L;

    private final String gespeicherteEmail;

    public SponsorplatzOidcUser(Collection<? extends GrantedAuthority> authorities,
                                OidcUser oidcUser,
                                String gespeicherteEmail) {
        super(authorities, oidcUser.getIdToken(), oidcUser.getUserInfo(), "sub");
        this.gespeicherteEmail = Objects.requireNonNull(gespeicherteEmail);
    }

    @Override
    public String getName() {
        return gespeicherteEmail;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof SponsorplatzOidcUser that
                && gespeicherteEmail.equals(that.gespeicherteEmail)
                && super.equals(other));
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), gespeicherteEmail);
    }
}

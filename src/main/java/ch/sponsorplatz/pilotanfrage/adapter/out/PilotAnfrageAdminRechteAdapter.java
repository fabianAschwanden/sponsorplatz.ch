package ch.sponsorplatz.pilotanfrage.adapter.out;

import ch.sponsorplatz.benutzer.AppUserRepository;
import ch.sponsorplatz.benutzer.PlatformRolle;
import ch.sponsorplatz.pilotanfrage.application.PilotAnfrageAdminRechtePort;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class PilotAnfrageAdminRechteAdapter implements PilotAnfrageAdminRechtePort {

    private final AppUserRepository benutzer;

    public PilotAnfrageAdminRechteAdapter(AppUserRepository benutzer) {
        this.benutzer = benutzer;
    }

    @Override
    public boolean istPlattformAdmin(UUID benutzerId) {
        return benutzer.findById(benutzerId)
                .map(user -> user.getPlatformRolle() == PlatformRolle.PLATFORM_ADMIN)
                .orElse(false);
    }
}

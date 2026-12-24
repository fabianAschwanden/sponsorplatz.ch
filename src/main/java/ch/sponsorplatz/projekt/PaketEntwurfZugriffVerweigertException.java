package ch.sponsorplatz.projekt;

import org.springframework.security.access.AccessDeniedException;

public class PaketEntwurfZugriffVerweigertException extends AccessDeniedException {

    public PaketEntwurfZugriffVerweigertException() {
        super("Keine Bearbeitungsberechtigung für diesen Paketentwurf.");
    }
}

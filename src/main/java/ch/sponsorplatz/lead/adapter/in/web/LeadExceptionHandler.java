package ch.sponsorplatz.lead.adapter.in.web;

import ch.sponsorplatz.lead.application.LeadFunktionDeaktiviertException;
import ch.sponsorplatz.lead.application.LeadNichtGefundenException;
import ch.sponsorplatz.lead.application.LeadZugriffVerweigertException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LeadExceptionHandler {

    @ExceptionHandler(LeadZugriffVerweigertException.class)
    public ModelAndView handleZugriffVerweigert() {
        return fehler(HttpStatus.FORBIDDEN, "Zugriff verweigert",
                "Sie haben keine Berechtigung, diese Kontakte zu sehen.");
    }

    @ExceptionHandler(LeadFunktionDeaktiviertException.class)
    public ModelAndView handleFunktionDeaktiviert() {
        return fehler(HttpStatus.NOT_FOUND, "Nicht gefunden", "Diese Seite ist nicht verfügbar.");
    }

    @ExceptionHandler(LeadNichtGefundenException.class)
    public ModelAndView handleNichtGefunden() {
        return fehler(HttpStatus.NOT_FOUND, "Nicht gefunden", "Dieser Kontakt ist nicht verfügbar.");
    }

    private ModelAndView fehler(HttpStatus status, String titel, String meldung) {
        ModelAndView model = new ModelAndView("error");
        model.setStatus(status);
        model.addObject("status", status.value());
        model.addObject("error", titel);
        model.addObject("message", meldung);
        return model;
    }
}

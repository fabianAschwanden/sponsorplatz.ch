package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.engagement.application.EngagementBeteiligungZugriffException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

@Component
@ControllerAdvice
public class EngagementBeteiligungZugriffAdvice {

    @ExceptionHandler(EngagementBeteiligungZugriffException.class)
    public ModelAndView handleZugriffVerweigert(EngagementBeteiligungZugriffException ex) {
        ModelAndView antwort = new ModelAndView("error");
        antwort.setStatus(HttpStatus.FORBIDDEN);
        antwort.addObject("status", HttpStatus.FORBIDDEN.value());
        antwort.addObject("error", "Zugriff verweigert");
        antwort.addObject("message", "Ihr habt keine Berechtigung für diese Aktion.");
        return antwort;
    }
}

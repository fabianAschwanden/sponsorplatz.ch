package ch.sponsorplatz.lead.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class LeadExceptionHandlerTest {

    @Test
    void verweigertKontakteOhneExistenzhinweis() {
        var antwort = new LeadExceptionHandler().handleZugriffVerweigert();

        assertThat(antwort.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(antwort.getViewName()).isEqualTo("error");
        assertThat(antwort.getModel())
                .containsEntry("status", HttpStatus.NOT_FOUND.value())
                .containsEntry("error", "Nicht gefunden")
                .containsEntry("message", "Diese Seite ist nicht verfügbar.");
    }
}

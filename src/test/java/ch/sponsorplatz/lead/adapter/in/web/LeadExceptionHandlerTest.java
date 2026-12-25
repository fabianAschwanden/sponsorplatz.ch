package ch.sponsorplatz.lead.adapter.in.web;

import ch.sponsorplatz.lead.application.LeadZugriffVerweigertException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class LeadExceptionHandlerTest {

    @Test
    void verweigertKontakteOhneExistenzhinweis() {
        var antwort = new LeadExceptionHandler().handleZugriffVerweigert();

        assertThat(antwort.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(antwort.getModel()).doesNotContainValue(LeadZugriffVerweigertException.class.getSimpleName());
    }
}

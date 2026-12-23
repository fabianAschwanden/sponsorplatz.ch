package ch.sponsorplatz.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class VersionHeaderFilterTest {

    private MockHttpServletResponse aufruf(String version, String pfad) throws Exception {
        MockHttpServletResponse antwort = new MockHttpServletResponse();
        new VersionHeaderFilter(version).doFilter(new MockHttpServletRequest("GET", pfad), antwort, new MockFilterChain());
        return antwort;
    }

    @Test
    void livezTraegtDieVersion() throws Exception {
        assertThat(aufruf("4d319aa", "/livez").getHeader(VersionHeaderFilter.HEADER)).isEqualTo("4d319aa");
    }

    @Test
    void anderePfadeOhneHeader() throws Exception {
        assertThat(aufruf("4d319aa", "/").getHeader(VersionHeaderFilter.HEADER)).isNull();
    }

    @Test
    void ungueltigerWertWirdUnbekannt() throws Exception {
        assertThat(aufruf("<script>", "/livez").getHeader(VersionHeaderFilter.HEADER)).isEqualTo("unbekannt");
        assertThat(aufruf("unbekannt", "/livez").getHeader(VersionHeaderFilter.HEADER)).isEqualTo("unbekannt");
    }
}

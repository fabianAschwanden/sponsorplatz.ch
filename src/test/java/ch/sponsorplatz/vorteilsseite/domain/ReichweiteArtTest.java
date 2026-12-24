package ch.sponsorplatz.vorteilsseite.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReichweiteArtTest {

    @Test
    void erkenntNurDenQrZusatzAlsQrAufruf() {
        assertThat(ReichweiteArt.ausQrZusatz("1")).isEqualTo(ReichweiteArt.AUFRUF_QR);
        assertThat(ReichweiteArt.ausQrZusatz(null)).isEqualTo(ReichweiteArt.AUFRUF);
        assertThat(ReichweiteArt.ausQrZusatz("")).isEqualTo(ReichweiteArt.AUFRUF);
        assertThat(ReichweiteArt.ausQrZusatz("2")).isEqualTo(ReichweiteArt.AUFRUF);
    }
}

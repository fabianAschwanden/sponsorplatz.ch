package ch.sponsorplatz.shared.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "sponsorplatz")
public class OeffentlichProperties {

    private boolean oeffentlich;
    private Betreiber betreiber = new Betreiber();

    @PostConstruct
    public void pruefeOeffentlichschaltung() {
        if (oeffentlich && (istLeer(betreiber.getName()) || istLeer(betreiber.getAnschrift()))) {
            throw new IllegalStateException(
                    "Öffentlichschaltung gesperrt: SPONSORPLATZ_BETREIBER_NAME und "
                            + "SPONSORPLATZ_BETREIBER_ANSCHRIFT müssen gesetzt sein.");
        }
    }

    private boolean istLeer(String wert) {
        return wert == null || wert.isBlank();
    }

    public boolean isOeffentlich() {
        return oeffentlich;
    }

    public void setOeffentlich(boolean oeffentlich) {
        this.oeffentlich = oeffentlich;
    }

    public Betreiber getBetreiber() {
        return betreiber;
    }

    public void setBetreiber(Betreiber betreiber) {
        this.betreiber = betreiber == null ? new Betreiber() : betreiber;
    }

    public static class Betreiber {

        private String name = "";
        private String anschrift = "";
        private String uid = "";
        private String kontakt = "";

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getAnschrift() {
            return anschrift;
        }

        public void setAnschrift(String anschrift) {
            this.anschrift = anschrift;
        }

        public String getUid() {
            return uid;
        }

        public void setUid(String uid) {
            this.uid = uid;
        }

        public String getKontakt() {
            return kontakt;
        }

        public void setKontakt(String kontakt) {
            this.kontakt = kontakt;
        }
    }
}

package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.engagement.application.EngagementBeteiligungEingabe;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungGegenleistungEingabe;
import ch.sponsorplatz.engagement.application.EngagementBeteiligungGegenleistungTyp;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class EngagementBeteiligungForm {

    private UUID sponsorId;
    private BigDecimal betragChf;
    private List<GegenleistungForm> gegenleistungen = new ArrayList<>();

    public UUID getSponsorId() {
        return sponsorId;
    }

    public void setSponsorId(UUID sponsorId) {
        this.sponsorId = sponsorId;
    }

    public BigDecimal getBetragChf() {
        return betragChf;
    }

    public void setBetragChf(BigDecimal betragChf) {
        this.betragChf = betragChf;
    }

    public List<GegenleistungForm> getGegenleistungen() {
        return gegenleistungen;
    }

    public void setGegenleistungen(List<GegenleistungForm> gegenleistungen) {
        this.gegenleistungen = gegenleistungen == null ? new ArrayList<>() : gegenleistungen;
    }

    public static EngagementBeteiligungForm fuerKatalog(List<EngagementBeteiligungGegenleistungTyp> katalog) {
        EngagementBeteiligungForm form = new EngagementBeteiligungForm();
        form.gegenleistungen = katalog.stream()
                .map(typ -> new GegenleistungForm(typ.code()))
                .toList();
        return form;
    }

    public EngagementBeteiligungEingabe zuEingabe() {
        List<EngagementBeteiligungGegenleistungEingabe> ausgewaehlt = gegenleistungen.stream()
                .filter(GegenleistungForm::isAusgewaehlt)
                .map(form -> new EngagementBeteiligungGegenleistungEingabe(
                        form.getTypCode(),
                        form.getReichweitePersonen(),
                        form.getReichweiteText(),
                        form.getVerfuegbarkeit()))
                .toList();
        return new EngagementBeteiligungEingabe(sponsorId, betragChf, ausgewaehlt);
    }

    public static class GegenleistungForm {
        private String typCode;
        private boolean ausgewaehlt;
        private Integer reichweitePersonen = 1;
        private String reichweiteText;
        private String verfuegbarkeit;

        public GegenleistungForm() {
        }

        GegenleistungForm(String typCode) {
            this.typCode = typCode;
        }

        public String getTypCode() {
            return typCode;
        }

        public void setTypCode(String typCode) {
            this.typCode = typCode;
        }

        public boolean isAusgewaehlt() {
            return ausgewaehlt;
        }

        public void setAusgewaehlt(boolean ausgewaehlt) {
            this.ausgewaehlt = ausgewaehlt;
        }

        public Integer getReichweitePersonen() {
            return reichweitePersonen;
        }

        public void setReichweitePersonen(Integer reichweitePersonen) {
            this.reichweitePersonen = reichweitePersonen;
        }

        public String getReichweiteText() {
            return reichweiteText;
        }

        public void setReichweiteText(String reichweiteText) {
            this.reichweiteText = reichweiteText;
        }

        public String getVerfuegbarkeit() {
            return verfuegbarkeit;
        }

        public void setVerfuegbarkeit(String verfuegbarkeit) {
            this.verfuegbarkeit = verfuegbarkeit;
        }
    }
}

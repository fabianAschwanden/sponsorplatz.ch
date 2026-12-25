package ch.sponsorplatz.engagement.adapter.in.web;

import ch.sponsorplatz.engagement.application.EngagementSchaufensterPflegeAnsicht;
import jakarta.validation.constraints.Size;

public class EngagementSchaufensterForm {

    private boolean freigegeben;

    @Size(max = 280, message = "{engagement.schaufenster.text.max}")
    private String bringtVerein;

    @Size(max = 280, message = "{engagement.schaufenster.text.max}")
    private String bringtSponsor;

    @Size(max = 280, message = "{engagement.schaufenster.text.max}")
    private String bringtMitglieder;

    public boolean isFreigegeben() {
        return freigegeben;
    }

    public void setFreigegeben(boolean freigegeben) {
        this.freigegeben = freigegeben;
    }

    public String getBringtVerein() {
        return bringtVerein;
    }

    public void setBringtVerein(String bringtVerein) {
        this.bringtVerein = bringtVerein;
    }

    public String getBringtSponsor() {
        return bringtSponsor;
    }

    public void setBringtSponsor(String bringtSponsor) {
        this.bringtSponsor = bringtSponsor;
    }

    public String getBringtMitglieder() {
        return bringtMitglieder;
    }

    public void setBringtMitglieder(String bringtMitglieder) {
        this.bringtMitglieder = bringtMitglieder;
    }

    public static EngagementSchaufensterForm von(EngagementSchaufensterPflegeAnsicht ansicht) {
        EngagementSchaufensterForm form = new EngagementSchaufensterForm();
        form.setFreigegeben(ansicht.freigegeben());
        form.setBringtVerein(ansicht.bringtVerein());
        form.setBringtSponsor(ansicht.bringtSponsor());
        form.setBringtMitglieder(ansicht.bringtMitglieder());
        return form;
    }
}

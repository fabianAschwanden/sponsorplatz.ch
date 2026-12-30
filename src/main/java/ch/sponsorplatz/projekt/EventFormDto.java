package ch.sponsorplatz.projekt;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public class EventFormDto {

    @NotBlank(message = "{event.validierung.name}")
    @Size(max = 255, message = "{event.validierung.nameLaenge}")
    private String name;

    @NotNull(message = "{event.validierung.datum}")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate datum;

    @NotBlank(message = "{event.validierung.ort}")
    @Size(max = 200, message = "{event.validierung.ortLaenge}")
    private String ort;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDate getDatum() {
        return datum;
    }

    public void setDatum(LocalDate datum) {
        this.datum = datum;
    }

    public String getOrt() {
        return ort;
    }

    public void setOrt(String ort) {
        this.ort = ort;
    }

    public static EventFormDto von(EventView event) {
        EventFormDto formular = new EventFormDto();
        formular.setName(event.name());
        formular.setDatum(event.datum());
        formular.setOrt(event.ort());
        return formular;
    }
}

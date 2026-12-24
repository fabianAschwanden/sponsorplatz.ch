package ch.sponsorplatz.projekt;

import ch.sponsorplatz.gegenleistung.application.GegenleistungEingabe;
import ch.sponsorplatz.gegenleistung.application.GegenleistungPaketAnwendung;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Form-DTO für Anlage / Bearbeitung eines SponsoringPakets.
 */
public class SponsoringPaketFormDto {

    private UUID id;
    private UUID entwurfId;

    @NotBlank(message = "Name ist Pflicht")
    @Size(min = 2, max = 255, message = "Name muss zwischen 2 und 255 Zeichen lang sein")
    private String name;

    private String beschreibung;

    private BigDecimal preisChf;

    private String gegenleistungen;

    @Valid
    @NotEmpty(message = "{projektDetail.pakete.gegenleistung.mindestensEine}")
    private List<GegenleistungFormDto> gegenleistungenListe = new ArrayList<>(
            List.of(new GegenleistungFormDto()));

    private int sortierung;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getEntwurfId() { return entwurfId; }
    public void setEntwurfId(UUID entwurfId) { this.entwurfId = entwurfId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getBeschreibung() { return beschreibung; }
    public void setBeschreibung(String beschreibung) { this.beschreibung = beschreibung; }

    public BigDecimal getPreisChf() { return preisChf; }
    public void setPreisChf(BigDecimal preisChf) { this.preisChf = preisChf; }

    public String getGegenleistungen() { return gegenleistungen; }
    public void setGegenleistungen(String gegenleistungen) { this.gegenleistungen = gegenleistungen; }

    public List<GegenleistungFormDto> getGegenleistungenListe() { return gegenleistungenListe; }
    public void setGegenleistungenListe(List<GegenleistungFormDto> gegenleistungenListe) {
        this.gegenleistungenListe = gegenleistungenListe;
    }

    public int getSortierung() { return sortierung; }
    public void setSortierung(int sortierung) { this.sortierung = sortierung; }

    public List<GegenleistungEingabe> zuEingaben() {
        return gegenleistungenListe == null ? List.of() : gegenleistungenListe.stream()
                .map(eingabe -> new GegenleistungEingabe(
                        eingabe.getTypCode(),
                        eingabe.getReichweitePersonen(),
                        eingabe.getReichweiteText(),
                        eingabe.getVerfuegbarkeit()))
                .toList();
    }

    public static SponsoringPaketFormDto von(SponsoringPaketView paket) {
        SponsoringPaketFormDto form = new SponsoringPaketFormDto();
        form.setId(paket.id());
        form.setName(paket.name());
        form.setBeschreibung(paket.beschreibung());
        form.setPreisChf(paket.preisChf());
        form.setGegenleistungenListe(paket.gegenleistungen().stream()
                .map(gegenleistung -> new GegenleistungFormDto(
                        gegenleistung.typCode(),
                        gegenleistung.reichweitePersonen(),
                        gegenleistung.reichweiteText(),
                        gegenleistung.verfuegbarkeit()))
                .collect(Collectors.toCollection(ArrayList::new)));
        return form;
    }

    public static SponsoringPaketFormDto von(PaketEntwurfView entwurf) {
        SponsoringPaketFormDto form = new SponsoringPaketFormDto();
        form.setEntwurfId(entwurf.id());
        form.setName(entwurf.paketname());
        List<GegenleistungFormDto> gegenleistungen = entwurf.gegenleistungen() == null
                ? List.of()
                : Arrays.stream(entwurf.gegenleistungen().split(","))
                        .map(String::trim)
                        .filter(GegenleistungPaketAnwendung::istBekannterTypCode)
                        .map(code -> new GegenleistungFormDto(code, null, null, null))
                        .toList();
        form.setGegenleistungenListe(new ArrayList<>(gegenleistungen));
        if (form.getGegenleistungenListe().isEmpty()) {
            form.setGegenleistungenListe(new ArrayList<>(List.of(new GegenleistungFormDto())));
        }
        return form;
    }

    public static class GegenleistungFormDto {
        @NotBlank(message = "{projektDetail.pakete.gegenleistung.typFehler}")
        private String typCode;

        @NotNull(message = "{projektDetail.pakete.gegenleistung.reichweiteFehler}")
        @Min(value = 1, message = "{projektDetail.pakete.gegenleistung.reichweiteFehler}")
        private Integer reichweitePersonen;

        @Size(max = 200, message = "{projektDetail.pakete.gegenleistung.reichweiteText}")
        private String reichweiteText;

        @NotBlank(message = "{projektDetail.pakete.gegenleistung.verfuegbarkeit}")
        @Size(max = 200, message = "{projektDetail.pakete.gegenleistung.verfuegbarkeit}")
        private String verfuegbarkeit;

        public GegenleistungFormDto() {
        }

        public GegenleistungFormDto(
                String typCode, Integer reichweitePersonen, String reichweiteText, String verfuegbarkeit) {
            this.typCode = typCode;
            this.reichweitePersonen = reichweitePersonen;
            this.reichweiteText = reichweiteText;
            this.verfuegbarkeit = verfuegbarkeit;
        }

        public String getTypCode() { return typCode; }
        public void setTypCode(String typCode) { this.typCode = typCode; }
        public Integer getReichweitePersonen() { return reichweitePersonen; }
        public void setReichweitePersonen(Integer reichweitePersonen) { this.reichweitePersonen = reichweitePersonen; }
        public String getReichweiteText() { return reichweiteText; }
        public void setReichweiteText(String reichweiteText) { this.reichweiteText = reichweiteText; }
        public String getVerfuegbarkeit() { return verfuegbarkeit; }
        public void setVerfuegbarkeit(String verfuegbarkeit) { this.verfuegbarkeit = verfuegbarkeit; }
    }
}


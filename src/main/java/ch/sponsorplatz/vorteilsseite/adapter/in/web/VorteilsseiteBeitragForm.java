package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

public class VorteilsseiteBeitragForm {

    @NotBlank(message = "{vorteilsseite.beitrag.titel.pflicht}")
    @Size(max = 120, message = "{vorteilsseite.beitrag.titel.laenge}")
    private String titel;

    @NotBlank(message = "{vorteilsseite.beitrag.text.pflicht}")
    @Size(max = 1500, message = "{vorteilsseite.beitrag.text.laenge}")
    private String text;

    private LocalDate datum;
    private UUID fotoId;

    @Size(max = 500, message = "{vorteilsseite.beitrag.foto.alt.laenge}")
    private String fotoAlternativtext;

    private MultipartFile fotoDatei;
    private UUID beitragId;

    public String getTitel() { return titel; }
    public void setTitel(String titel) { this.titel = titel; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public LocalDate getDatum() { return datum; }
    public void setDatum(LocalDate datum) { this.datum = datum; }

    public UUID getFotoId() { return fotoId; }
    public void setFotoId(UUID fotoId) { this.fotoId = fotoId; }

    public String getFotoAlternativtext() { return fotoAlternativtext; }
    public void setFotoAlternativtext(String fotoAlternativtext) {
        this.fotoAlternativtext = fotoAlternativtext;
    }

    public MultipartFile getFotoDatei() { return fotoDatei; }
    public void setFotoDatei(MultipartFile fotoDatei) { this.fotoDatei = fotoDatei; }

    public UUID getBeitragId() { return beitragId; }
    public void setBeitragId(UUID beitragId) { this.beitragId = beitragId; }
}

package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.shared.pdf.PdfGeneratorService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseitePdfPort;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteTeilenKitView;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class VorteilsseitePdfAdapter implements VorteilsseitePdfPort {

    private final PdfGeneratorService pdfGenerator;

    public VorteilsseitePdfAdapter(PdfGeneratorService pdfGenerator) {
        this.pdfGenerator = pdfGenerator;
    }

    @Override
    public byte[] erzeugePlakat(VorteilsseiteTeilenKitView kit) {
        return pdfGenerator.erzeuge("vorteilsseite/plakat", Map.of(
                "vereinName", kit.vereinName(),
                "partnerinAnzeige", kit.partnerinAnzeige(),
                "adresse", kit.adresse(),
                "qrCodeDataUrl", kit.qrCodeDataUrl(),
                "nichtVerteilen", kit.nichtVerteilen(),
                "verteilHinweis", kit.verteilHinweis()), "");
    }
}

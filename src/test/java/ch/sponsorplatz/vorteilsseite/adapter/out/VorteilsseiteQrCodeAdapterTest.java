package ch.sponsorplatz.vorteilsseite.adapter.out;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class VorteilsseiteQrCodeAdapterTest {

    @Test
    void qrCodeEnthaeltDieVollstaendigeVorteilsseitenAdresse() throws Exception {
        String adresse = "https://public.example/v/abc23456";
        String dataUrl = new VorteilsseiteQrCodeAdapter().erzeugeDataUrl(adresse);
        byte[] png = Base64.getDecoder().decode(dataUrl.substring("data:image/png;base64,".length()));
        var bild = ImageIO.read(new ByteArrayInputStream(png));
        var quelle = new BufferedImageLuminanceSource(bild);
        var bitmap = new BinaryBitmap(new HybridBinarizer(quelle));

        assertThat(new MultiFormatReader().decode(bitmap).getText()).isEqualTo(adresse);
    }
}

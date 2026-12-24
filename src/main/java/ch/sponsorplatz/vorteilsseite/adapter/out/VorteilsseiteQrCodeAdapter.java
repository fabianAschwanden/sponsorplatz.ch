package ch.sponsorplatz.vorteilsseite.adapter.out;

import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteQrCodePort;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

@Component
public class VorteilsseiteQrCodeAdapter implements VorteilsseiteQrCodePort {

    private static final int BILDGROESSE = 360;

    @Override
    public String erzeugeDataUrl(String inhalt) {
        try {
            var matrix = new QRCodeWriter().encode(inhalt, BarcodeFormat.QR_CODE, BILDGROESSE, BILDGROESSE);
            BufferedImage bild = new BufferedImage(BILDGROESSE, BILDGROESSE, BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < BILDGROESSE; x++) {
                for (int y = 0; y < BILDGROESSE; y++) {
                    bild.setRGB(x, y, matrix.get(x, y) ? Color.BLACK.getRGB() : Color.WHITE.getRGB());
                }
            }
            ByteArrayOutputStream ausgabe = new ByteArrayOutputStream();
            if (!ImageIO.write(bild, "png", ausgabe)) {
                throw new IOException("PNG-Format ist nicht verfügbar.");
            }
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(ausgabe.toByteArray());
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("QR-Code konnte nicht erzeugt werden.", e);
        }
    }
}

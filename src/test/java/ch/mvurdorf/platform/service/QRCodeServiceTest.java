package ch.mvurdorf.platform.service;

import io.nayuki.qrcodegen.QrCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Base64;

import static io.nayuki.qrcodegen.QrCode.Ecc.MEDIUM;
import static org.assertj.core.api.Assertions.assertThat;

class QRCodeServiceTest {

    private static final String PREFIX = "data:image/png;base64,";
    private static final int SCALE = 8;
    private static final int BORDER = 1;

    private final QRCodeService service = new QRCodeService();

    @Test
    @DisplayName("the data URI is a PNG rendering the QR code of the text")
    void dataUri_matchesQrCode() throws Exception {
        var text = "1000001:jako27-ab3x9";

        var dataUri = service.dataUri(text);

        assertThat(dataUri).startsWith(PREFIX);
        var image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(dataUri.substring(PREFIX.length()))));
        assertThat(image).as("valid PNG").isNotNull();

        var expected = QrCode.encodeText(text, MEDIUM);
        var size = (expected.size + 2 * BORDER) * SCALE;
        assertThat(image.getWidth()).isEqualTo(size);
        assertThat(image.getHeight()).isEqualTo(size);
        for (var y = -BORDER; y < expected.size + BORDER; y++) {
            for (var x = -BORDER; x < expected.size + BORDER; x++) {
                assertThat(isDark(image, x, y)).as("module (%d,%d)", x, y).isEqualTo(expected.getModule(x, y));
            }
        }
    }

    @Test
    @DisplayName("different texts yield different data URIs")
    void dataUri_differsByText() {
        assertThat(service.dataUri("1000001:jako27-aaaaa")).isNotEqualTo(service.dataUri("1000001:jako27-bbbbb"));
    }

    /**
     * Samples the center pixel of the given module (getModule returns false outside the symbol, i.e. for the border).
     */
    private static boolean isDark(BufferedImage image, int moduleX, int moduleY) {
        var rgb = image.getRGB((moduleX + BORDER) * SCALE + SCALE / 2, (moduleY + BORDER) * SCALE + SCALE / 2) & 0xFFFFFF;
        return rgb == 0x000000;
    }
}

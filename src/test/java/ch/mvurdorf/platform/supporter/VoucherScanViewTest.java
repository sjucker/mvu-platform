package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.security.AuthenticatedUser;
import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.ALREADY_REDEEMED;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.EXPIRED;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.NOT_ELIGIBLE;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.REDEEMED;
import static org.assertj.core.api.Assertions.assertThat;

@ViewPackages(classes = VoucherScanView.class)
class VoucherScanViewTest extends BrowserlessTest {

    private final List<String> redemptions = new ArrayList<>();
    private VoucherRedemptionDto redemptionResult;
    private RuntimeException redemptionFailure;
    private VoucherScanView view;

    private final SupporterService service = new SupporterService(null, null, null, null, null, null, null, null) {
        @Override
        public VoucherRedemptionDto redeemVoucher(String qrText, String redeemedBy) {
            redemptions.add("%s/%s".formatted(qrText, redeemedBy));
            if (redemptionFailure != null) {
                throw redemptionFailure;
            }
            return redemptionResult;
        }
    };

    private final AuthenticatedUser authenticatedUser = new AuthenticatedUser(null, null, null) {
        @Override
        public String getName() {
            return "Scanner";
        }
    };

    @BeforeEach
    void attach() {
        view = new VoucherScanView(service, authenticatedUser);
        UI.getCurrent().add(view);
    }

    @Test
    void onAttach() {
        assertThat(executedJavaScript()).anySatisfy(js -> assertThat(js).contains("mvuVoucherScanner.start"));
        assertThat(result().isVisible()).isFalse();
        assertThat(videoContainer().isVisible()).isTrue();
    }

    @Test
    void onDetach() {
        UI.getCurrent().remove(view);

        assertThat(executedJavaScript()).anySatisfy(js -> assertThat(js).contains("mvuVoucherScanner.stop"));
    }

    @Test
    @DisplayName("shows a redeemed voucher and hides the camera")
    void onQrCode_redeemed() {
        redemptionResult = redemption(REDEEMED, null, null);

        view.onQrCode("qr-text");

        assertThat(redemptions).containsExactly("qr-text/Scanner");
        assertThat(title()).isEqualTo("✓ Eingelöst");
        assertThat(paragraphs()).contains("Max Muster", "Jahreskonzert", "Code: jako27-abc");
        assertThat(result().isVisible()).isTrue();
        assertThat(videoContainer().isVisible()).as("camera is hidden while a result is shown").isFalse();
    }

    @Test
    @DisplayName("shows when and by whom an already redeemed voucher was redeemed")
    void onQrCode_alreadyRedeemed() {
        redemptionResult = redemption(ALREADY_REDEEMED, LocalDateTime.of(2026, 3, 1, 19, 30), "Kasse");

        view.onQrCode("qr-text");

        assertThat(title()).isEqualTo("✗ Bereits eingelöst");
        assertThat(paragraphs()).contains("Eingelöst am 01.03.2026 19:30 von Kasse");
    }

    @Test
    @DisplayName("shows a dash as redeemer of an already redeemed voucher without redeemer")
    void onQrCode_alreadyRedeemedByUnknown() {
        redemptionResult = redemption(ALREADY_REDEEMED, LocalDateTime.of(2026, 3, 1, 19, 30), null);

        view.onQrCode("qr-text");

        assertThat(paragraphs()).contains("Eingelöst am 01.03.2026 19:30 von -");
    }

    @Test
    @DisplayName("shows an expired voucher with its validity date")
    void onQrCode_expired() {
        redemptionResult = redemption(EXPIRED, null, null);

        view.onQrCode("qr-text");

        assertThat(title()).isEqualTo("✗ Abgelaufen");
        assertThat(paragraphs()).contains("Gültig bis 31.12.2026");
    }

    @Test
    @DisplayName("shows a voucher as not eligible when the supporter has not paid in time")
    void onQrCode_notEligible() {
        redemptionResult = redemption(NOT_ELIGIBLE, null, null);

        view.onQrCode("qr-text");

        assertThat(title()).isEqualTo("✗ Nicht berechtigt");
        assertThat(paragraphs()).contains("Der Supporter hat in der geforderten Zeit nicht bezahlt.");
    }

    @Test
    @DisplayName("shows an invalid QR code")
    void onQrCode_invalid() {
        redemptionResult = VoucherRedemptionDto.invalid();

        view.onQrCode("garbage");

        assertThat(title()).isEqualTo("✗ Ungültiger QR-Code");
        assertThat(paragraphs()).containsExactly("Der QR-Code ist kein gültiger Gutschein.");
    }

    @Test
    @DisplayName("shows an error and the next button when the redemption fails")
    void onQrCode_error() {
        redemptionFailure = new IllegalStateException("boom");

        view.onQrCode("qr-text");

        assertThat(title()).isEqualTo("✗ Fehler");
        assertThat(paragraphs()).containsExactly("Der Gutschein konnte nicht geprüft werden. Bitte nochmals scannen.");
        assertThat(result().isVisible()).as("the next button must be shown, the client has paused the scanner").isTrue();
    }

    @Test
    @DisplayName("next voucher clears the result and resumes the scanner")
    void next() {
        redemptionResult = redemption(REDEEMED, null, null);
        view.onQrCode("qr-text");

        test(find(Button.class).withText("Nächster Gutschein").single()).click();

        assertThat(result().isVisible()).isFalse();
        assertThat(result().getChildren()).isEmpty();
        assertThat(videoContainer().isVisible()).isTrue();
        assertThat(executedJavaScript()).anySatisfy(js -> assertThat(js).contains("mvuVoucherScanner.resume"));
    }

    @Test
    void onCameraError() {
        view.onCameraError("NotAllowedError");

        assertThat(test(find(Notification.class).last()).getText())
                .isEqualTo("Kamera konnte nicht gestartet werden: NotAllowedError");
    }

    private static VoucherRedemptionDto redemption(VoucherRedemptionDto.Status status, LocalDateTime redeemedAt, String redeemedBy) {
        return new VoucherRedemptionDto(status, "Max Muster", "Jahreskonzert", "jako27-abc",
                                        LocalDate.of(2026, 12, 31), redeemedAt, redeemedBy);
    }

    private List<String> executedJavaScript() {
        return getExecutedJavaScript().getExecutions().stream().map(Object::toString).toList();
    }

    private String title() {
        return find(H3.class).single().getText();
    }

    private List<String> paragraphs() {
        return result().getChildren()
                       .filter(Paragraph.class::isInstance)
                       .map(it -> ((Paragraph) it).getText())
                       .toList();
    }

    /**
     * @return the result box (the second Div, the first one contains the video)
     */
    private Div result() {
        return (Div) view.getComponentAt(2);
    }

    private Div videoContainer() {
        return (Div) view.getComponentAt(1);
    }
}

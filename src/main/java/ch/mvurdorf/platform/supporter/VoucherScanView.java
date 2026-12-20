package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.security.AuthenticatedUser;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.dom.Style;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.theme.lumo.LumoUtility.BorderRadius;
import com.vaadin.flow.theme.lumo.LumoUtility.BoxSizing;
import com.vaadin.flow.theme.lumo.LumoUtility.FontSize;
import com.vaadin.flow.theme.lumo.LumoUtility.Margin;
import com.vaadin.flow.theme.lumo.LumoUtility.Padding;
import com.vaadin.flow.theme.lumo.LumoUtility.TextColor;
import com.vaadin.flow.theme.lumo.LumoUtility.Width;
import jakarta.annotation.security.RolesAllowed;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import static ch.mvurdorf.platform.security.LoginService.SUPPORTER_GROUP;
import static ch.mvurdorf.platform.ui.ComponentUtil.primaryButton;
import static ch.mvurdorf.platform.utils.FormatUtil.formatDate;
import static ch.mvurdorf.platform.utils.FormatUtil.formatDateTime;
import static com.vaadin.flow.component.button.ButtonVariant.LUMO_LARGE;
import static com.vaadin.flow.component.notification.Notification.Position.TOP_CENTER;
import static java.util.Objects.requireNonNullElse;
import static org.vaadin.lineawesome.LineAwesomeIconUrl.QRCODE_SOLID;

@Slf4j
@PageTitle("Gutschein scannen")
@Route("supporter/scan")
// redeeming writes to the database, so read-only supporter users are not allowed (also hides the menu entry)
@RolesAllowed({SUPPORTER_GROUP + "_WRITE"})
@Menu(order = 7.1, icon = QRCODE_SOLID)
@JsModule("./voucher-scanner.ts")
@NpmPackage(value = "qr-scanner", version = "1.4.2")
public class VoucherScanView extends VerticalLayout {

    private final SupporterService supporterService;
    private final AuthenticatedUser authenticatedUser;

    private final Element video = new Element("video");
    private final Div videoContainer = new Div();
    private final Div result = new Div();

    public VoucherScanView(SupporterService supporterService, AuthenticatedUser authenticatedUser) {
        this.supporterService = supporterService;
        this.authenticatedUser = authenticatedUser;

        // small padding and no fixed margins, so the camera uses the full width of a phone screen
        setPadding(false);
        addClassNames(Padding.SMALL, Margin.Horizontal.AUTO);
        setMaxWidth("600px");

        video.setAttribute("playsinline", true);
        video.setAttribute("muted", true);
        // square viewfinder that always fits on the screen together with the instructions;
        // object-fit cover crops the camera image instead of letterboxing it (qr-scanner adjusts its scan region)
        video.getStyle().setWidth("100%").set("aspect-ratio", "1").setMaxHeight("60dvh")
             .set("object-fit", "cover").setDisplay(Style.Display.BLOCK)
             .setBorderRadius("var(--lumo-border-radius-l)");
        videoContainer.addClassName(Width.FULL);
        videoContainer.getElement().appendChild(video);

        result.addClassNames(Width.FULL, Padding.MEDIUM, BorderRadius.LARGE, BoxSizing.BORDER);
        result.setVisible(false);

        var instructions = new Paragraph("QR-Code des Gutscheins in die Kamera halten. Gültige Gutscheine werden automatisch eingelöst.");
        instructions.addClassNames(FontSize.SMALL, TextColor.SECONDARY, Margin.NONE);

        add(instructions, videoContainer, result);
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        getElement().executeJs("window.mvuVoucherScanner.start($0, $1)", video, getElement());
    }

    @Override
    protected void onDetach(DetachEvent detachEvent) {
        // the element is already detached, so a call on it would not be sent: run it on the page instead
        detachEvent.getUI().getPage().executeJs("window.mvuVoucherScanner.stop()");
        super.onDetach(detachEvent);
    }

    @ClientCallable
    void onQrCode(@Nullable String text) {
        try {
            showResult(supporterService.redeemVoucher(text, authenticatedUser.getName()));
        } catch (RuntimeException e) {
            // the client has already paused the scanner, so a result with the "next" button must always be shown
            log.error("could not redeem voucher", e);
            showError();
        }
    }

    @ClientCallable
    void onCameraError(String message) {
        log.warn("could not start camera for voucher scanning: {}", message);
        Notification.show("Kamera konnte nicht gestartet werden: " + message, 10_000, TOP_CENTER);
    }

    private void showResult(VoucherRedemptionDto redemption) {
        var success = redemption.status() == VoucherRedemptionDto.Status.REDEEMED;
        startResult(success, switch (redemption.status()) {
            case REDEEMED -> "✓ Eingelöst";
            case ALREADY_REDEEMED -> "✗ Bereits eingelöst";
            case EXPIRED -> "✗ Abgelaufen";
            case NOT_ELIGIBLE -> "✗ Nicht berechtigt";
            case INVALID -> "✗ Ungültiger QR-Code";
        });

        if (redemption.status() != VoucherRedemptionDto.Status.INVALID) {
            result.add(new Paragraph(redemption.supporterName()));
            var description = new Paragraph(redemption.description());
            description.getStyle().setFontWeight("bold");
            result.add(description, new Paragraph("Code: " + redemption.code()));
        }
        switch (redemption.status()) {
            case ALREADY_REDEEMED -> result.add(new Paragraph("Eingelöst am %s von %s".formatted(formatDateTime(redemption.redeemedAt()),
                                                                                                 requireNonNullElse(redemption.redeemedBy(), "-"))));
            case EXPIRED -> result.add(new Paragraph("Gültig bis " + formatDate(redemption.validUntil())));
            case NOT_ELIGIBLE -> result.add(new Paragraph("Der Supporter hat in der geforderten Zeit nicht bezahlt."));
            case INVALID -> result.add(new Paragraph("Der QR-Code ist kein gültiger Gutschein."));
            case REDEEMED -> {
                // the title already says everything, no additional details needed
            }
        }
        finishResult();
    }

    private void showError() {
        startResult(false, "✗ Fehler");
        result.add(new Paragraph("Der Gutschein konnte nicht geprüft werden. Bitte nochmals scannen."));
        finishResult();
    }

    private void startResult(boolean success, String titleText) {
        result.removeAll();
        result.getStyle().setBackground(success ? "var(--lumo-success-color-10pct)" : "var(--lumo-error-color-10pct)")
              .setBorder("2px solid " + (success ? "var(--lumo-success-color)" : "var(--lumo-error-color)"));
        var title = new H3(titleText);
        title.addClassNames(FontSize.XXLARGE, Margin.Top.NONE);
        title.getStyle().setColor(success ? "var(--lumo-success-text-color)" : "var(--lumo-error-text-color)");
        result.add(title);
    }

    private void finishResult() {
        var next = primaryButton("Nächster Gutschein", this::next);
        next.addClassNames(Width.FULL, Margin.Top.MEDIUM);
        next.addThemeVariants(LUMO_LARGE);
        result.add(next);
        // the scanner is paused while a result is shown: hide the camera so the result is visible without scrolling on a phone
        videoContainer.setVisible(false);
        result.setVisible(true);
    }

    private void next() {
        result.setVisible(false);
        result.removeAll();
        videoContainer.setVisible(true);
        getElement().executeJs("window.mvuVoucherScanner.resume()");
    }
}

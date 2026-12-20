package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.service.QRCodeService;
import ch.mvurdorf.platform.utils.HtmlPdfUtil;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static ch.mvurdorf.platform.supporter.SupporterType.GOENNER;
import static ch.mvurdorf.platform.supporter.SupporterType.PASSIVMITGLIED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

class SupporterVoucherPdfServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    private final SupporterVoucherPdfService service = new SupporterVoucherPdfService(null, new QRCodeService());

    @Test
    @DisplayName("vouchers are selected by prefix and type, leaving out redeemed and expired ones, sorted by name")
    void select() {
        var muster = supporter(1000001L, "Max", "Muster", GOENNER, true, TODAY.minusMonths(2),
                               voucher(GOENNER, "ab-12345", null, TODAY),
                               voucher(GOENNER, "abc-11111", null, TODAY),
                               voucher(GOENNER, "ab-redee", LocalDateTime.of(2026, 12, 1, 12, 0), TODAY),
                               voucher(GOENNER, "ab-expir", null, TODAY.minusDays(1)));
        var beispiel = supporter(1000002L, "Anna", "Beispiel", GOENNER, true, TODAY.minusMonths(2), voucher(GOENNER, "ab-22222", null, TODAY));
        var noPost = supporter(1000003L, "Paul", "Ohnepost", GOENNER, false, TODAY.minusMonths(2), voucher(GOENNER, "ab-33333", null, TODAY));
        var oldPayment = supporter(1000004L, "Eva", "Ärni", GOENNER, true, TODAY.minusMonths(13), voucher(GOENNER, "ab-44444", null, TODAY));
        var passiv = supporter(1000005L, "Tom", "Passiv", PASSIVMITGLIED, true, TODAY, voucher(PASSIVMITGLIED, "ab-55555", null, TODAY));
        var switched = supporter(1000006L, "Lea", "Gewechselt", PASSIVMITGLIED, true, TODAY, voucher(GOENNER, "ab-66666", null, TODAY));
        var supporters = List.of(muster, beispiel, noPost, oldPayment, passiv, switched);

        assertThat(codes(SupporterVoucherPdfService.select(supporters, "ab", GOENNER, null, true, TODAY)))
                .as("group (prefix and voucher type) must match, redeemed and expired are left out, sorted by name")
                .containsExactly("ab-44444", "ab-22222", "ab-66666", "ab-12345");
        assertThat(codes(SupporterVoucherPdfService.select(supporters, "ab", GOENNER, null, false, TODAY)))
                .containsExactly("ab-44444", "ab-22222", "ab-66666", "ab-12345", "ab-33333");
        assertThat(codes(SupporterVoucherPdfService.select(supporters, "ab", GOENNER, 12, true, TODAY)))
                .containsExactly("ab-22222", "ab-66666", "ab-12345");
        assertThat(codes(SupporterVoucherPdfService.select(supporters, " ABC ", GOENNER, null, true, TODAY)))
                .containsExactly("abc-11111");
        assertThat(codes(SupporterVoucherPdfService.select(supporters, "ab", PASSIVMITGLIED, null, true, TODAY)))
                .containsExactly("ab-55555");
        assertThat(SupporterVoucherPdfService.select(supporters, "xy", GOENNER, null, true, TODAY)).isEmpty();
    }

    @Test
    @DisplayName("the voucher document lays out two vouchers per row with QR code, type, name and code")
    void voucherDocument_html() {
        var document = service.voucherDocument(entries());

        assertThat(document.select("table.vouchers > tbody > tr")).hasSize(2);
        assertThat(document.select("td.voucher")).hasSize(3);
        assertThat(document.select("td.empty")).as("odd last row is padded").hasSize(1);
        assertThat(document.select("td.qr img")).allSatisfy(img -> assertThat(img.attr("src")).startsWith("data:image/png;base64,"));
        assertThat(document.select(".type").eachText()).containsExactly("GÖNNER", "GÖNNER", "PASSIVMITGLIED");
        assertThat(document.select(".name").eachText()).containsExactly("Anna Beispiel", "Max Muster", "Tom Passiv");
        assertThat(document.select(".code").eachText()).containsExactly("ab-22222", "ab-12345", "ab-55555");
        assertThat(document.select(".valid-until")).as("validity is not printed").isEmpty();
    }

    @Test
    @DisplayName("the voucher document renders to a single A4 portrait PDF page")
    void voucherDocument_pdf() throws Exception {
        var pdf = HtmlPdfUtil.toPdf(service.voucherDocument(entries()));

        try (var document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);
            var mediaBox = document.getPage(0).getMediaBox();
            assertThat(mediaBox.getWidth()).as("A4 portrait").isCloseTo(595f, offset(1f));
            assertThat(mediaBox.getHeight()).isCloseTo(842f, offset(1f));
            var text = new PDFTextStripper().getText(document);
            assertThat(text).contains("GÖNNER", "PASSIVMITGLIED", "Anna Beispiel", "Max Muster", "ab-22222", "ab-12345",
                                      "Gratis Getränk")
                            .doesNotContain("Gültig bis");
        }
    }

    private static List<SupporterVoucherPdfService.Entry> entries() {
        var supporters = List.of(supporter(1000001L, "Max", "Muster", GOENNER, true, TODAY, voucher(GOENNER, "ab-12345", null, TODAY)),
                                 supporter(1000002L, "Anna", "Beispiel", GOENNER, true, TODAY, voucher(GOENNER, "ab-22222", null, TODAY)));
        var passiv = supporter(1000005L, "Tom", "Passiv", PASSIVMITGLIED, true, TODAY, voucher(PASSIVMITGLIED, "ab-55555", null, TODAY));
        var entries = new ArrayList<>(SupporterVoucherPdfService.select(supporters, "ab", GOENNER, null, true, TODAY));
        entries.addAll(SupporterVoucherPdfService.select(List.of(passiv), "ab", PASSIVMITGLIED, null, true, TODAY));
        return entries;
    }

    private static List<String> codes(List<SupporterVoucherPdfService.Entry> entries) {
        return entries.stream().map(entry -> entry.voucher().code()).toList();
    }

    private static SupporterVoucherDto voucher(SupporterType type, String code, LocalDateTime redeemedAt, LocalDate validUntil) {
        return new SupporterVoucherDto(code, "Gratis Getränk", validUntil, redeemedAt, null, null, code.substring(0, code.indexOf('-')), type);
    }

    private static SupporterDto supporter(Long externalId, String vorname, String nachname, SupporterType type, boolean post,
                                          LocalDate lastPayment, SupporterVoucherDto... vouchers) {
        return new SupporterDto(externalId, type, externalId, "uuid-" + vorname, "Lieber", vorname, nachname,
                                "Bahnhofstrasse", "1", "8902", "Urdorf", "CH", null, null, null, null,
                                post, false, null,
                                List.of(new SupporterPaymentDto(lastPayment, BigDecimal.TEN, null, null, null)),
                                List.of(vouchers));
    }
}

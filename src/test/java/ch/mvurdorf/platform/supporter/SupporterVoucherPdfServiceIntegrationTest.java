package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.jooq.tables.daos.SupporterDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterPaymentDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterVoucherDao;
import ch.mvurdorf.platform.jooq.tables.daos.VoucherDao;
import ch.mvurdorf.platform.service.QRCodeService;
import ch.mvurdorf.platform.testing.AbstractIntegrationTest;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER;
import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER_PAYMENT;
import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER_VOUCHER;
import static ch.mvurdorf.platform.supporter.SupporterType.GOENNER;
import static ch.mvurdorf.platform.supporter.SupporterType.PASSIVMITGLIED;
import static ch.mvurdorf.platform.utils.DateUtil.now;
import static ch.mvurdorf.platform.utils.DateUtil.today;
import static org.assertj.core.api.Assertions.assertThat;

class SupporterVoucherPdfServiceIntegrationTest extends AbstractIntegrationTest {

    private SupporterService supporterService;
    private SupporterVoucherPdfService service;

    @BeforeEach
    void setUp() {
        var configuration = jooqDsl.configuration();
        supporterService = new SupporterService(jooqDsl, new SupporterDao(configuration), new VoucherDao(configuration),
                                                new SupporterPaymentDao(configuration), new SupporterVoucherDao(configuration),
                                                null, new QRCodeService(), null);
        service = new SupporterVoucherPdfService(supporterService, new QRCodeService());
    }

    @Test
    @DisplayName("prefixes leave out expired vouchers and other types, latest validity first")
    void prefixes() {
        supporterService.createVouchers("old", "Jahreskonzert 2025", today().minusDays(1), GOENNER, null);
        supporterService.createVouchers("jako27", "Jahreskonzert 2027", today().plusMonths(2), GOENNER, null);
        supporterService.createVouchers("fest", "Sommerfest", today().plusMonths(6), GOENNER, null);
        supporterService.createVouchers("passiv", "Nur Passivmitglieder", today().plusMonths(3), PASSIVMITGLIED, null);

        assertThat(service.prefixes(GOENNER))
                .as("expired and other types are left out, latest validity first")
                .extracting(VoucherPrefixDto::prefix)
                .containsExactly("fest", "jako27");
        assertThat(service.prefixes(PASSIVMITGLIED)).extracting(VoucherPrefixDto::label)
                                                    .containsExactly("passiv (Nur Passivmitglieder)");
    }

    @Test
    @DisplayName("export creates a PDF with the matching vouchers, or nothing for an unknown prefix")
    void export() throws Exception {
        var muster = supporter(GOENNER, "Max", "Muster", true);
        payment(muster, 1);
        var beispiel = supporter(GOENNER, "Anna", "Beispiel", true);
        payment(beispiel, 24);
        var ohnePost = supporter(GOENNER, "Paul", "Ohnepost", false);
        payment(ohnePost, 1);
        supporter(PASSIVMITGLIED, "Tom", "Passiv", true);
        supporterService.createVouchers("jako27", "Gratis Getränk", today().plusMonths(2), GOENNER, null);
        supporterService.createVouchers("jako27", "Gratis Getränk", today().plusMonths(2), PASSIVMITGLIED, null);

        assertThat(text(service.export("jako27", GOENNER, null, true)))
                .contains("GÖNNER", "Max Muster", "Anna Beispiel", "Gratis Getränk", code(muster), code(beispiel))
                .doesNotContain("Paul Ohnepost", "Tom Passiv", "PASSIVMITGLIED");
        assertThat(text(service.export("jako27", GOENNER, 12, false)))
                .contains("Max Muster", "Paul Ohnepost")
                .doesNotContain("Anna Beispiel");
        assertThat(service.export("unknown", GOENNER, null, false)).isEmpty();
    }

    @Test
    @DisplayName("the voucher QR code is a valid PNG encoding the external id and voucher code")
    void qrCode() throws Exception {
        var voucher = new SupporterVoucherDto("jako27-ab3x9", "Gratis Getränk", today(), null, null, null, "jako27", GOENNER);

        var png = supporterService.qrCode(1000001L, voucher);

        assertThat(ImageIO.read(new ByteArrayInputStream(png))).as("valid PNG").isNotNull();
        assertThat(SupporterService.voucherQrText(1000001L, "jako27-ab3x9")).isEqualTo("1000001:jako27-ab3x9");
    }

    private static String text(Optional<byte[]> pdf) throws Exception {
        assertThat(pdf).isPresent();
        try (var document = Loader.loadPDF(pdf.get())) {
            return new PDFTextStripper().getText(document);
        }
    }

    private static String code(Long supporterId) {
        return jooqDsl.select(SUPPORTER_VOUCHER.CODE)
                      .from(SUPPORTER_VOUCHER)
                      .where(SUPPORTER_VOUCHER.FK_SUPPORTER.eq(supporterId))
                      .fetchSingle(SUPPORTER_VOUCHER.CODE);
    }

    private static Long supporter(SupporterType type, String vorname, String nachname, boolean kommunikationPost) {
        return jooqDsl.insertInto(SUPPORTER)
                      .set(SUPPORTER.TYPE, type.name())
                      .set(SUPPORTER.VORNAME, vorname)
                      .set(SUPPORTER.NACHNAME, nachname)
                      .set(SUPPORTER.STRASSE, "Bahnhofstrasse")
                      .set(SUPPORTER.STRASSE_NR, "1")
                      .set(SUPPORTER.PLZ, "8902")
                      .set(SUPPORTER.ORT, "Urdorf")
                      .set(SUPPORTER.ANREDE, "Lieber")
                      .set(SUPPORTER.KOMMUNIKATION_EMAIL, false)
                      .set(SUPPORTER.KOMMUNIKATION_POST, kommunikationPost)
                      .set(SUPPORTER.REGISTERED_AT, now())
                      .set(SUPPORTER.UUID, UUID.randomUUID().toString())
                      .set(SUPPORTER.EXTERNAL_ID, (long) nachname.hashCode())
                      .returning(SUPPORTER.ID)
                      .fetchSingle(SUPPORTER.ID);
    }

    private static void payment(Long supporterId, int monthsAgo) {
        jooqDsl.insertInto(SUPPORTER_PAYMENT)
               .set(SUPPORTER_PAYMENT.FK_SUPPORTER, supporterId)
               .set(SUPPORTER_PAYMENT.DATUM, today().minusMonths(monthsAgo))
               .set(SUPPORTER_PAYMENT.AMOUNT, BigDecimal.TEN)
               .set(SUPPORTER_PAYMENT.CREATED_AT, now())
               .set(SUPPORTER_PAYMENT.CREATED_BY, "tester")
               .execute();
    }
}

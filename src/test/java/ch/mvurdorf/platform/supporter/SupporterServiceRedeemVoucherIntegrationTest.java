package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.jooq.tables.daos.SupporterDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterPaymentDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterVoucherDao;
import ch.mvurdorf.platform.jooq.tables.daos.VoucherDao;
import ch.mvurdorf.platform.testing.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER;
import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER_PAYMENT;
import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER_VOUCHER;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.ALREADY_REDEEMED;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.EXPIRED;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.INVALID;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.NOT_ELIGIBLE;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.REDEEMED;
import static ch.mvurdorf.platform.utils.DateUtil.now;
import static ch.mvurdorf.platform.utils.DateUtil.today;
import static org.assertj.core.api.Assertions.assertThat;

class SupporterServiceRedeemVoucherIntegrationTest extends AbstractIntegrationTest {

    private static final long EXTERNAL_ID = 1000001L;

    private SupporterService service;
    private Long supporterId;

    @BeforeEach
    void setUp() {
        var configuration = jooqDsl.configuration();
        service = new SupporterService(jooqDsl, new SupporterDao(configuration), new VoucherDao(configuration),
                                       new SupporterPaymentDao(configuration), new SupporterVoucherDao(configuration),
                                       null, null, null);
        supporterId = jooqDsl.insertInto(SUPPORTER)
                             .set(SUPPORTER.TYPE, SupporterType.PASSIVMITGLIED.name())
                             .set(SUPPORTER.VORNAME, "Max")
                             .set(SUPPORTER.NACHNAME, "Muster")
                             .set(SUPPORTER.STRASSE, "Bahnhofstrasse")
                             .set(SUPPORTER.STRASSE_NR, "1")
                             .set(SUPPORTER.PLZ, "8902")
                             .set(SUPPORTER.ORT, "Urdorf")
                             .set(SUPPORTER.ANREDE, "Lieber")
                             .set(SUPPORTER.KOMMUNIKATION_EMAIL, false)
                             .set(SUPPORTER.KOMMUNIKATION_POST, true)
                             .set(SUPPORTER.REGISTERED_AT, now())
                             .set(SUPPORTER.UUID, UUID.randomUUID().toString())
                             .set(SUPPORTER.EXTERNAL_ID, EXTERNAL_ID)
                             .returning(SUPPORTER.ID)
                             .fetchOne(SUPPORTER.ID);
    }

    @Test
    @DisplayName("a valid voucher is redeemed only once")
    void redeemVoucher_valid() {
        voucher("konzert-abcde", today(), null);

        var first = service.redeemVoucher(EXTERNAL_ID + ":konzert-abcde", "Scanner");
        assertThat(first.status()).isEqualTo(REDEEMED);
        assertThat(first.supporterName()).isEqualTo("Max Muster");
        assertThat(first.redeemedBy()).isEqualTo("Scanner");
        assertThat(first.redeemedAt()).isNotNull();

        var second = service.redeemVoucher(EXTERNAL_ID + ":konzert-abcde", "Other");
        assertThat(second.status()).isEqualTo(ALREADY_REDEEMED);
        assertThat(second.redeemedBy()).isEqualTo("Scanner");
    }

    @Test
    @DisplayName("an expired voucher is not redeemed")
    void redeemVoucher_expired() {
        voucher("alt-abcde", today().minusDays(1), null);

        assertThat(service.redeemVoucher(EXTERNAL_ID + ":alt-abcde", "Scanner").status()).isEqualTo(EXPIRED);
        assertThat(redeemedBy("alt-abcde")).isNull();
    }

    @Test
    @DisplayName("a voucher requiring a recent payment is only redeemed after such a payment")
    void redeemVoucher_recentPayment() {
        voucher("paid-abcde", today().plusMonths(1), 12);

        assertThat(service.redeemVoucher(EXTERNAL_ID + ":paid-abcde", "Scanner").status()).isEqualTo(NOT_ELIGIBLE);

        jooqDsl.insertInto(SUPPORTER_PAYMENT)
               .set(SUPPORTER_PAYMENT.FK_SUPPORTER, supporterId)
               .set(SUPPORTER_PAYMENT.DATUM, today().minusMonths(2))
               .set(SUPPORTER_PAYMENT.AMOUNT, BigDecimal.TEN)
               .set(SUPPORTER_PAYMENT.CREATED_AT, now())
               .set(SUPPORTER_PAYMENT.CREATED_BY, "tester")
               .execute();

        assertThat(service.redeemVoucher(EXTERNAL_ID + ":paid-abcde", "Scanner").status()).isEqualTo(REDEEMED);
    }

    @Test
    @DisplayName("invalid QR codes are rejected without redeeming anything")
    void redeemVoucher_invalidQrCode() {
        voucher("konzert-abcde", today(), null);

        assertThat(service.redeemVoucher(null, "Scanner").status()).isEqualTo(INVALID);
        assertThat(service.redeemVoucher("", "Scanner").status()).isEqualTo(INVALID);
        assertThat(service.redeemVoucher("https://example.com", "Scanner").status()).isEqualTo(INVALID);
        assertThat(service.redeemVoucher("konzert-abcde", "Scanner").status()).isEqualTo(INVALID);
        assertThat(service.redeemVoucher("999:konzert-abcde", "Scanner").status()).isEqualTo(INVALID);
        assertThat(service.redeemVoucher(EXTERNAL_ID + ":unknown", "Scanner").status()).isEqualTo(INVALID);
        assertThat(redeemedBy("konzert-abcde")).isNull();
    }

    private void voucher(String code, LocalDate validUntil, Integer paidWithinMonths) {
        jooqDsl.insertInto(SUPPORTER_VOUCHER)
               .set(SUPPORTER_VOUCHER.FK_SUPPORTER, supporterId)
               .set(SUPPORTER_VOUCHER.CODE, code)
               .set(SUPPORTER_VOUCHER.DESCRIPTION, "Gratis Getränk")
               .set(SUPPORTER_VOUCHER.VALID_UNTIL, validUntil)
               .set(SUPPORTER_VOUCHER.PAID_WITHIN_MONTHS, paidWithinMonths)
               .set(SUPPORTER_VOUCHER.CODE_PREFIX, code.substring(0, code.indexOf('-')))
               .set(SUPPORTER_VOUCHER.TYPE, SupporterType.PASSIVMITGLIED.name())
               .execute();
    }

    private String redeemedBy(String code) {
        return jooqDsl.select(SUPPORTER_VOUCHER.REDEEMED_BY)
                      .from(SUPPORTER_VOUCHER)
                      .where(SUPPORTER_VOUCHER.CODE.eq(code))
                      .fetchOne(SUPPORTER_VOUCHER.REDEEMED_BY);
    }
}

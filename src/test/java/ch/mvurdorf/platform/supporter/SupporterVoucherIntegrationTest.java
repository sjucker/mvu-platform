package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.jooq.tables.daos.SupporterDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterPaymentDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterVoucherDao;
import ch.mvurdorf.platform.jooq.tables.daos.VoucherDao;
import ch.mvurdorf.platform.jooq.tables.pojos.SupporterVoucher;
import ch.mvurdorf.platform.service.MailService;
import ch.mvurdorf.platform.testing.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER;
import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER_VOUCHER;
import static ch.mvurdorf.platform.supporter.SupporterType.GOENNER;
import static ch.mvurdorf.platform.supporter.SupporterType.PASSIVMITGLIED;
import static ch.mvurdorf.platform.utils.DateUtil.now;
import static ch.mvurdorf.platform.utils.DateUtil.today;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class SupporterVoucherIntegrationTest extends AbstractIntegrationTest {

    private SupporterService service;

    @BeforeEach
    void setUp() {
        var configuration = jooqDsl.configuration();
        service = new SupporterService(jooqDsl, new SupporterDao(configuration), new VoucherDao(configuration),
                                       new SupporterPaymentDao(configuration), new SupporterVoucherDao(configuration),
                                       null, null, mock(MailService.class));
    }

    @Test
    @DisplayName("vouchers are created for existing and new supporters and are selectable by prefix and type")
    void createVouchers_byPrefixAndType() {
        create(PASSIVMITGLIED, "Existing");
        create(GOENNER, "Goenner");

        service.createVouchers("konzert-27", "Konzert", today().plusMonths(1), PASSIVMITGLIED, null);
        service.createVouchers("konzert-27", "Konzert", today().plusMonths(1), GOENNER, null);
        service.createVouchers("bar", "Bar", today().plusMonths(1), PASSIVMITGLIED, null);
        create(PASSIVMITGLIED, "New");

        assertThat(names("konzert-27", PASSIVMITGLIED)).as("existing and newly registered supporters")
                                                       .containsExactly("Existing", "New");
        assertThat(names("konzert-27", GOENNER)).containsExactly("Goenner");
        assertThat(names("bar", PASSIVMITGLIED)).containsExactly("Existing", "New");
        assertThat(jooqDsl.selectFrom(SUPPORTER_VOUCHER).fetchInto(SupporterVoucher.class))
                .allSatisfy(voucher -> assertThat(voucher.getCode()).startsWith(voucher.getCodePrefix() + "-"));
    }

    @Test
    @DisplayName("the voucher prefix is required and unique per supporter type, ignoring case")
    void createVouchers_invalidPrefix() {
        create(PASSIVMITGLIED, "Existing");
        service.createVouchers("bar", "Bar", today().plusMonths(1), PASSIVMITGLIED, null);

        assertThatThrownBy(() -> service.createVouchers(" ", "Bar", today().plusMonths(1), PASSIVMITGLIED, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createVouchers("BAR", "Bar", today().plusMonths(1), PASSIVMITGLIED, null))
                .as("case is ignored").isInstanceOf(IllegalArgumentException.class);

        assertThat(service.voucherPrefixExists("bar", GOENNER)).as("the other type can use the same prefix").isFalse();
        assertThat(jooqDsl.fetchCount(SUPPORTER_VOUCHER)).isEqualTo(1);
    }

    private List<String> names(String prefix, SupporterType type) {
        return jooqDsl.select(SUPPORTER.NACHNAME)
                      .from(SUPPORTER_VOUCHER)
                      .join(SUPPORTER).on(SUPPORTER.ID.eq(SUPPORTER_VOUCHER.FK_SUPPORTER))
                      .where(SUPPORTER_VOUCHER.CODE_PREFIX.eq(prefix),
                             SUPPORTER_VOUCHER.TYPE.eq(type.name()))
                      .orderBy(SUPPORTER.NACHNAME)
                      .fetch(SUPPORTER.NACHNAME);
    }

    private void create(SupporterType type, String nachname) {
        service.create(new SupporterDto(null, type, null, null, "Lieber", "Max", nachname, "Bahnhofstrasse", "1", "8902", "Urdorf", "CH",
                                        null, null, null, null, false, false, now(), List.of(), List.of()));
    }
}

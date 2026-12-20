package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.jooq.tables.daos.SupporterDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterPaymentDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterVoucherDao;
import ch.mvurdorf.platform.jooq.tables.daos.VoucherDao;
import ch.mvurdorf.platform.jooq.tables.pojos.Supporter;
import ch.mvurdorf.platform.jooq.tables.pojos.SupporterPayment;
import ch.mvurdorf.platform.jooq.tables.pojos.SupporterVoucher;
import ch.mvurdorf.platform.jooq.tables.pojos.Voucher;
import ch.mvurdorf.platform.service.MailService;
import ch.mvurdorf.platform.service.QRBillService;
import ch.mvurdorf.platform.service.QRCodeService;
import ch.mvurdorf.platform.utils.DateUtil;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.QuerySortOrder;
import com.vaadin.flow.data.provider.SortDirection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record1;
import org.jooq.SortField;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER;
import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER_PAYMENT;
import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER_VOUCHER;
import static ch.mvurdorf.platform.jooq.Tables.VOUCHER;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.ALREADY_REDEEMED;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.EXPIRED;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.INVALID;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.NOT_ELIGIBLE;
import static ch.mvurdorf.platform.supporter.VoucherRedemptionDto.Status.REDEEMED;
import static java.lang.Integer.MAX_VALUE;
import static java.util.Locale.ROOT;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.math.NumberUtils.toLong;
import static org.jooq.Records.mapping;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.multiset;
import static org.jooq.impl.DSL.select;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupporterService {

    public static final String SORT_LAST_PAYMENT = "lastPayment";

    private final DSLContext jooqDsl;
    private final SupporterDao supporterDao;
    private final VoucherDao voucherDao;
    private final SupporterPaymentDao supporterPaymentDao;
    private final SupporterVoucherDao supporterVoucherDao;
    private final QRBillService qrBillService;
    private final QRCodeService qrCodeService;
    private final MailService mailService;

    public ConfigurableFilterDataProvider<SupporterDto, Void, String> dataProvider() {
        var dataProvider = DataProvider.<SupporterDto, String>fromFilteringCallbacks(
                query -> fetch(query.getFilter().orElse(null), sortFields(query.getSortOrders()), query.getOffset(), query.getLimit()),
                query -> count(query.getFilter().orElse(null))
        );
        return dataProvider.withConfigurableFilter();
    }

    public List<SupporterDto> fetchAll() {
        return fetchAll(DSL.trueCondition());
    }

    public List<SupporterDto> fetchAll(Condition condition) {
        return fetch(condition, List.of(), 0, MAX_VALUE);
    }

    private Stream<SupporterDto> fetch(String filter, List<SortField<?>> sortFields, int offset, int limit) {
        return fetch(filterCondition(filter), sortFields, offset, limit).stream();
    }

    private Optional<SupporterDto> fetch(Condition condition) {
        return fetch(condition, List.of(), 0, 1).stream().findFirst();
    }

    private static List<SortField<?>> sortFields(List<QuerySortOrder> sortOrders) {
        var sortFields = new ArrayList<SortField<?>>();
        for (var sortOrder : sortOrders) {
            if (SORT_LAST_PAYMENT.equals(sortOrder.getSorted())) {
                var lastPayment = DSL.field(select(DSL.max(SUPPORTER_PAYMENT.DATUM))
                                                    .from(SUPPORTER_PAYMENT)
                                                    .where(SUPPORTER_PAYMENT.FK_SUPPORTER.eq(SUPPORTER.ID)));
                sortFields.add(sortOrder.getDirection() == SortDirection.ASCENDING
                                       ? lastPayment.asc().nullsFirst()
                                       : lastPayment.desc().nullsLast());
            }
        }
        sortFields.add(SUPPORTER.ID.asc());
        return sortFields;
    }

    private List<SupporterDto> fetch(Condition condition, List<SortField<?>> sortFields, int offset, int limit) {
        return jooqDsl.select(
                              SUPPORTER,
                              multiset(
                                      select(SUPPORTER_PAYMENT.DATUM,
                                             SUPPORTER_PAYMENT.AMOUNT,
                                             SUPPORTER_PAYMENT.BEMERKUNG,
                                             SUPPORTER_PAYMENT.CREATED_AT,
                                             SUPPORTER_PAYMENT.CREATED_BY)
                                              .from(SUPPORTER_PAYMENT)
                                              .where(SUPPORTER_PAYMENT.FK_SUPPORTER.eq(SUPPORTER.ID))
                                              .orderBy(SUPPORTER_PAYMENT.DATUM.desc())
                              ).convertFrom(it -> it.map(mapping(SupporterPaymentDto::new))),
                              multiset(
                                      select(SUPPORTER_VOUCHER.CODE,
                                             SUPPORTER_VOUCHER.DESCRIPTION,
                                             SUPPORTER_VOUCHER.VALID_UNTIL,
                                             SUPPORTER_VOUCHER.REDEEMED_AT,
                                             SUPPORTER_VOUCHER.REDEEMED_BY,
                                             SUPPORTER_VOUCHER.PAID_WITHIN_MONTHS,
                                             SUPPORTER_VOUCHER.CODE_PREFIX,
                                             SUPPORTER_VOUCHER.TYPE.convertFrom(SupporterType::valueOf))
                                              .from(SUPPORTER_VOUCHER)
                                              .where(SUPPORTER_VOUCHER.FK_SUPPORTER.eq(SUPPORTER.ID))
                                              .orderBy(SUPPORTER_VOUCHER.VALID_UNTIL.desc())
                              ).convertFrom(it -> it.map(mapping(SupporterVoucherDto::new)))
                      )
                      .from(SUPPORTER)
                      .where(condition)
                      .orderBy(sortFields)
                      .offset(offset)
                      .limit(limit)
                      .fetch(it -> {
                          var supporterRecord = it.value1();
                          return new SupporterDto(
                                  supporterRecord.getId(),
                                  SupporterType.valueOf(supporterRecord.getType()),
                                  supporterRecord.getExternalId(),
                                  supporterRecord.getUuid(),
                                  supporterRecord.getAnrede(),
                                  supporterRecord.getVorname(),
                                  supporterRecord.getNachname(),
                                  supporterRecord.getStrasse(),
                                  supporterRecord.getStrasseNr(),
                                  supporterRecord.getPlz(),
                                  supporterRecord.getOrt(),
                                  supporterRecord.getCountryCode(),
                                  supporterRecord.getEmail(),
                                  supporterRecord.getBirthday(),
                                  supporterRecord.getBemerkung(),
                                  supporterRecord.getInterneNotiz(),
                                  supporterRecord.getKommunikationPost(),
                                  supporterRecord.getKommunikationEmail(),
                                  supporterRecord.getRegisteredAt(),
                                  it.value2(),
                                  it.value3()
                          );
                      });
    }

    private int count(String filter) {
        return jooqDsl.fetchCount(SUPPORTER, filterCondition(filter));

    }

    private static Condition filterCondition(String filter) {
        if (isBlank(filter)) {
            return DSL.trueCondition();
        }

        var filterAsLong = toLong(filter);
        return DSL.or(
                SUPPORTER.VORNAME.containsIgnoreCase(filter),
                SUPPORTER.NACHNAME.containsIgnoreCase(filter),
                SUPPORTER.EMAIL.containsIgnoreCase(filter),
                filterAsLong > 0 ? SUPPORTER.EXTERNAL_ID.contains(filterAsLong) : DSL.noCondition()
        );
    }

    public boolean exists(String email) {
        return supporterDao.fetchOptionalByEmail(email).isPresent();
    }

    public long create(SupporterDto supporter) {
        var externalId = getNextExternalId();
        var newSupporter = new Supporter(null,
                                         supporter.vorname(),
                                         supporter.nachname(),
                                         supporter.strasse(),
                                         supporter.ort(),
                                         supporter.email(),
                                         supporter.bemerkung(),
                                         supporter.kommunikationPost(),
                                         supporter.kommunikationEmail(),
                                         DateUtil.now(),
                                         externalId,
                                         supporter.anrede(),
                                         UUID.randomUUID().toString(),
                                         supporter.plz(),
                                         supporter.strasseNr(),
                                         supporter.countryCode(),
                                         supporter.type().name(),
                                         null, // birthday can only be set in the supporter portal
                                         null); // internal note is only set by the board
        supporterDao.insert(newSupporter);

        voucherDao.fetchRangeOfValidUntil(DateUtil.today(), DateUtil.MAX_DATE).stream()
                  .filter(voucher -> SupporterType.valueOf(voucher.getType()) == supporter.type())
                  .forEach(voucher -> supporterVoucherDao.insert(new SupporterVoucher(null,
                                                                                      newSupporter.getId(),
                                                                                      getCode(voucher.getCodePrefix()),
                                                                                      voucher.getDescription(),
                                                                                      voucher.getValidUntil(),
                                                                                      null,
                                                                                      null,
                                                                                      voucher.getPaidWithinMonths(),
                                                                                      voucher.getCodePrefix(),
                                                                                      voucher.getType())));

        mailService.sendSupporterRegistrationEmail(newSupporter);
        return externalId;
    }

    /**
     * Updates only the fields a supporter can edit in the portal, so that concurrent changes to other columns
     * (e.g. the internal note set by the board) are not overwritten.
     */
    public void update(SupporterEditDto supporter) {
        var updated = jooqDsl.update(SUPPORTER)
                             .set(SUPPORTER.ANREDE, supporter.getAnrede())
                             .set(SUPPORTER.VORNAME, supporter.getVorname())
                             .set(SUPPORTER.NACHNAME, supporter.getNachname())
                             .set(SUPPORTER.STRASSE, supporter.getStrasse())
                             .set(SUPPORTER.STRASSE_NR, supporter.getStrasseNr())
                             .set(SUPPORTER.PLZ, supporter.getPlz())
                             .set(SUPPORTER.ORT, supporter.getOrt())
                             .set(SUPPORTER.EMAIL, supporter.getEmail())
                             .set(SUPPORTER.BIRTHDAY, supporter.getBirthday())
                             .set(SUPPORTER.BEMERKUNG, supporter.getBemerkung())
                             .set(SUPPORTER.KOMMUNIKATION_POST, supporter.isKommunikationPost())
                             .set(SUPPORTER.KOMMUNIKATION_EMAIL, supporter.isKommunikationEmail())
                             .where(SUPPORTER.ID.eq(supporter.getId()))
                             .execute();
        if (updated == 0) {
            throw new NoSuchElementException("supporter %d not found".formatted(supporter.getId()));
        }
    }

    /**
     * Saves the result of the board's edit dialog: new payments and the internal note, in one transaction.
     * The note is only written if it was changed in the dialog, so a save based on a stale grid row
     * does not overwrite a note that someone else has changed in the meantime.
     */
    @Transactional
    public void save(SupporterDto supporter, SupporterDialog.Result result, String user) {
        addPayments(supporter.id(), result.newPayments(), user);

        var newNotiz = normalizeNotiz(result.interneNotiz());
        if (!Objects.equals(newNotiz, normalizeNotiz(supporter.interneNotiz()))) {
            jooqDsl.update(SUPPORTER)
                   .set(SUPPORTER.INTERNE_NOTIZ, newNotiz)
                   .where(SUPPORTER.ID.eq(supporter.id()))
                   .execute();
        }
    }

    private static String normalizeNotiz(String notiz) {
        return isBlank(notiz) ? null : notiz.strip();
    }

    private long getNextExternalId() {
        return jooqDsl.select(DSL.max(SUPPORTER.EXTERNAL_ID))
                      .from(SUPPORTER)
                      .fetchOptional(Record1::value1)
                      .map(it -> it + 1L)
                      .orElse(1000001L);
    }

    private void addPayments(Long supporterId, List<SupporterPaymentDto> payments, String user) {
        payments.forEach(payment -> supporterPaymentDao.insert(new SupporterPayment(null,
                                                                                    supporterId,
                                                                                    payment.datum(),
                                                                                    payment.amount(),
                                                                                    payment.bemerkung(),
                                                                                    DateUtil.now(),
                                                                                    user)));
    }

    public Optional<byte[]> qrBill(Long externalId) {
        return fetch(SUPPORTER.EXTERNAL_ID.eq(externalId))
                .map(supporter -> {
                    var out = new ByteArrayOutputStream();
                    qrBillService.supporter(supporter, supporter.type().getAmount(), out);
                    return out.toByteArray();
                });
    }

    public Optional<byte[]> qrBillPdf(Long externalId) {
        return fetch(SUPPORTER.EXTERNAL_ID.eq(externalId))
                .flatMap(supporter -> qrBillService.supporterPdf(supporter, supporter.type().getAmount()));
    }

    public Optional<SupporterDto> findByUUID(String uuid) {
        return fetch(SUPPORTER.UUID.equal(uuid));
    }

    public byte[] qrCode(Long externalId, SupporterVoucherDto voucher) {
        try {
            var out = new ByteArrayOutputStream();
            qrCodeService.generate(voucherQrText(externalId, voucher.code()), new MemoryCacheImageOutputStream(out));
            return out.toByteArray();
        } catch (IOException e) {
            return new byte[0];
        }
    }

    /**
     * @return the code-prefixes of the still valid vouchers created for the given type, newest first (one entry per
     * prefix)
     */
    public List<VoucherPrefixDto> voucherPrefixes(SupporterType type) {
        return jooqDsl.select(VOUCHER.CODE_PREFIX, max(VOUCHER.DESCRIPTION))
                      .from(VOUCHER)
                      .where(VOUCHER.TYPE.eq(type.name()))
                      .and(VOUCHER.VALID_UNTIL.ge(DateUtil.today()))
                      .groupBy(VOUCHER.CODE_PREFIX)
                      .orderBy(max(VOUCHER.VALID_UNTIL).desc(), VOUCHER.CODE_PREFIX)
                      .fetch(mapping(VoucherPrefixDto::new));
    }

    /**
     * @return the content of a voucher's QR code (scanned when the voucher is redeemed)
     */
    public static String voucherQrText(Long externalId, String code) {
        return "%s:%s".formatted(externalId, code);
    }

    /**
     * @param paidWithinMonths the voucher is only accessible for supporters with a payment in the last n months
     *                         (evaluated when the supporter views the voucher, null = no restriction)
     * @throws IllegalArgumentException if the prefix is blank or already used for the given type, as prefix and type
     *                                  identify a group of vouchers
     */
    @Transactional
    public void createVouchers(String prefix, String description, LocalDate validUntil, SupporterType type, Integer paidWithinMonths) {
        if (isBlank(prefix)) {
            throw new IllegalArgumentException("voucher prefix is required");
        }
        if (voucherPrefixExists(prefix, type)) {
            throw new IllegalArgumentException("voucher prefix %s already exists for %s".formatted(prefix, type));
        }

        // insert voucher-template for new registrations
        voucherDao.insert(new Voucher(null, prefix, description, validUntil, type.name(), paidWithinMonths));

        // add for all existing ones
        supporterDao.findAll().stream()
                    .filter(supporter -> SupporterType.valueOf(supporter.getType()) == type)
                    .forEach(supporter -> supporterVoucherDao.insert(new SupporterVoucher(null,
                                                                                          supporter.getId(),
                                                                                          getCode(prefix),
                                                                                          description,
                                                                                          validUntil,
                                                                                          null,
                                                                                          null,
                                                                                          paidWithinMonths,
                                                                                          prefix,
                                                                                          type.name())));
    }

    public boolean voucherPrefixExists(String prefix, SupporterType type) {
        return jooqDsl.fetchExists(VOUCHER, VOUCHER.CODE_PREFIX.equalIgnoreCase(prefix), VOUCHER.TYPE.eq(type.name()));
    }

    /**
     * Redeems the voucher encoded in the given QR code (format {@code <externalId>:<code>}, see {@link #qrCode}).
     * The voucher is redeemed only if it is not yet redeemed, not expired and accessible for the supporter.
     */
    public VoucherRedemptionDto redeemVoucher(String qrCode, String redeemedBy) {
        var result = tryRedeemVoucher(qrCode, redeemedBy);
        // the raw QR code text is not logged: it is unvalidated input (may contain line breaks or unrelated personal data)
        if (result.status() == INVALID) {
            log.info("invalid voucher QR code scanned by {}", redeemedBy);
        } else {
            log.info("voucher '{}' scanned by {}: {}", result.code(), redeemedBy, result.status());
        }
        return result;
    }

    private VoucherRedemptionDto tryRedeemVoucher(String qrCode, String redeemedBy) {
        var parts = qrCode == null ? new String[0] : qrCode.strip().split(":", 2);
        if (parts.length != 2 || toLong(parts[0], -1L) < 0) {
            return VoucherRedemptionDto.invalid();
        }
        var externalId = toLong(parts[0]);
        var code = parts[1];

        var supporter = fetch(SUPPORTER.EXTERNAL_ID.eq(externalId)).orElse(null);
        if (supporter == null) {
            return VoucherRedemptionDto.invalid();
        }
        var voucher = findVoucher(supporter, code).orElse(null);
        if (voucher == null) {
            return VoucherRedemptionDto.invalid();
        }

        var today = DateUtil.today();
        if (voucher.redeemedAt() != null) {
            return VoucherRedemptionDto.of(ALREADY_REDEEMED, supporter, voucher);
        }
        if (today.isAfter(voucher.validUntil())) {
            return VoucherRedemptionDto.of(EXPIRED, supporter, voucher);
        }
        if (!supporter.accessibleVouchers(today).contains(voucher)) {
            return VoucherRedemptionDto.of(NOT_ELIGIBLE, supporter, voucher);
        }

        // only redeem if still unredeemed, so concurrent scans cannot redeem twice
        var updated = jooqDsl.update(SUPPORTER_VOUCHER)
                             .set(SUPPORTER_VOUCHER.REDEEMED_AT, DateUtil.now())
                             .set(SUPPORTER_VOUCHER.REDEEMED_BY, redeemedBy)
                             .where(SUPPORTER_VOUCHER.FK_SUPPORTER.eq(supporter.id()))
                             .and(SUPPORTER_VOUCHER.CODE.eq(code))
                             .and(SUPPORTER_VOUCHER.REDEEMED_AT.isNull())
                             .execute();

        var reloaded = fetch(SUPPORTER.ID.eq(supporter.id())).flatMap(it -> findVoucher(it, code)).orElse(voucher);
        return VoucherRedemptionDto.of(updated > 0 ? REDEEMED : ALREADY_REDEEMED, supporter, reloaded);
    }

    private static Optional<SupporterVoucherDto> findVoucher(SupporterDto supporter, String code) {
        return supporter.vouchers().stream().filter(it -> it.code().equals(code)).findFirst();
    }

    private static String getCode(String prefix) {
        return "%s-%s".formatted(prefix,
                                 RandomStringUtils.insecure().nextAlphanumeric(5).toLowerCase(ROOT));
    }
}

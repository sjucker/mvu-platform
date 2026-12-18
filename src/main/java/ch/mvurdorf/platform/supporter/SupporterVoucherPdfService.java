package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.service.QRCodeService;
import ch.mvurdorf.platform.utils.DateUtil;
import ch.mvurdorf.platform.utils.FormatUtil;
import ch.mvurdorf.platform.utils.HtmlPdfUtil;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;

import java.text.Collator;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static ch.mvurdorf.platform.jooq.Tables.SUPPORTER;
import static java.util.Comparator.comparing;
import static java.util.Comparator.nullsLast;
import static java.util.Locale.GERMAN;

/**
 * Renders the vouchers of supporters into a printable A4 PDF (2 vouchers per row, with cut lines), for supporters
 * who cannot use the digital vouchers in the supporter portal.
 */
@Service
@RequiredArgsConstructor
public class SupporterVoucherPdfService {

    // only CSS 2.1 (plus paged media) is supported by the PDF renderer, hence the tables
    private static final String STYLE = """
            @page { size: A4 portrait; margin: 10mm; }
            body { margin: 0; font-family: Arial, Helvetica, sans-serif; }
            table.vouchers { width: 189mm; table-layout: fixed; border-collapse: collapse; }
            table.vouchers tr { page-break-inside: avoid; }
            td.voucher { width: 94.5mm; height: 65mm; padding: 0; border: 0.3mm dashed #999999; vertical-align: middle; }
            td.empty { width: 94.5mm; height: 65mm; padding: 0; }
            table.card { width: 94mm; table-layout: fixed; border-collapse: collapse; }
            td.qr { width: 40mm; padding: 0 0 0 4mm; vertical-align: middle; }
            td.qr img { width: 36mm; height: 36mm; }
            td.info { padding: 0 4mm 0 3mm; vertical-align: middle; }
            .type { font-size: 9pt; font-weight: bold; letter-spacing: 0.5pt; color: #666666; }
            .name { font-size: 13pt; font-weight: bold; margin-top: 2mm; }
            .description { font-size: 10pt; margin-top: 3mm; }
            .valid-until { font-size: 8pt; color: #666666; margin-top: 1mm; }
            .code { font-family: 'Courier New', Courier, monospace; font-size: 12pt; font-weight: bold; margin-top: 4mm; }
            """;

    private static final Comparator<Object> NAME_ORDER = Collator.getInstance(GERMAN);

    private final SupporterService supporterService;
    private final QRCodeService qrCodeService;

    record Entry(SupporterDto supporter, SupporterVoucherDto voucher) {
    }

    /**
     * @param prefix           the code-prefix of the vouchers (as entered when they were created)
     * @param paidWithinMonths only supporters with a payment in the last n months (null = no restriction)
     * @param postOnly         only supporters who want to be contacted by post
     * @return the PDF, empty if no voucher matches
     */
    public Optional<byte[]> export(String prefix, SupporterType type, Integer paidWithinMonths, boolean postOnly) {
        var supporters = supporterService.fetchAll(SUPPORTER.TYPE.eq(type.name()));
        var entries = select(supporters, prefix, type, paidWithinMonths, postOnly, DateUtil.today());
        if (entries.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(HtmlPdfUtil.toPdf(voucherDocument(entries)));
    }

    /**
     * @return the unredeemed and still valid vouchers with the given prefix of the matching supporters, sorted by name
     */
    static List<Entry> select(List<SupporterDto> supporters, String prefix, SupporterType type, Integer paidWithinMonths,
                              boolean postOnly, LocalDate today) {
        var codePrefix = prefix.strip() + "-";
        return supporters.stream()
                         .filter(supporter -> supporter.type() == type)
                         .filter(supporter -> !postOnly || supporter.kommunikationPost())
                         .filter(supporter -> paidWithinMonths == null
                                 || supporter.lastPayment()
                                             .filter(payment -> !payment.isBefore(today.minusMonths(paidWithinMonths)))
                                             .isPresent())
                         .sorted(comparing(SupporterDto::nachname, nullsLast(NAME_ORDER))
                                         .thenComparing(SupporterDto::vorname, nullsLast(NAME_ORDER)))
                         .flatMap(supporter -> supporter.vouchers().stream()
                                                        .filter(voucher -> voucher.code().startsWith(codePrefix))
                                                        .filter(voucher -> voucher.redeemedAt() == null)
                                                        .filter(voucher -> voucher.validUntil() == null || !today.isAfter(voucher.validUntil()))
                                                        .map(voucher -> new Entry(supporter, voucher)))
                         .toList();
    }

    Document voucherDocument(List<Entry> entries) {
        var document = Jsoup.parse("<!DOCTYPE html><html><head></head><body></body></html>");
        document.head().appendElement("meta").attr("charset", "UTF-8");
        document.head().appendElement("style").text(STYLE);

        var table = document.body().appendElement("table").addClass("vouchers").appendElement("tbody");
        Element row = null;
        for (var i = 0; i < entries.size(); i++) {
            if (i % 2 == 0) {
                row = table.appendElement("tr");
            }
            voucher(row.appendElement("td").addClass("voucher"), entries.get(i));
        }
        if (entries.size() % 2 == 1) {
            row.appendElement("td").addClass("empty");
        }
        return document;
    }

    private void voucher(Element cell, Entry entry) {
        var supporter = entry.supporter();
        var voucher = entry.voucher();
        var card = cell.appendElement("table").addClass("card").appendElement("tbody").appendElement("tr");
        card.appendElement("td").addClass("qr")
            .appendElement("img").attr("src", qrCodeService.dataUri(SupporterService.voucherQrText(supporter.externalId(), voucher.code())));
        var info = card.appendElement("td").addClass("info");
        info.appendElement("div").addClass("type").text(supporter.type().getDescription().toUpperCase(GERMAN));
        info.appendElement("div").addClass("name").text(supporter.fullName());
        info.appendElement("div").addClass("description").text(voucher.description());
        if (voucher.validUntil() != null) {
            info.appendElement("div").addClass("valid-until").text("Gültig bis " + FormatUtil.formatDate(voucher.validUntil()));
        }
        info.appendElement("div").addClass("code").text(voucher.code());
    }
}

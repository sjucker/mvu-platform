package ch.mvurdorf.platform.supporter;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static ch.mvurdorf.platform.utils.FormatUtil.formatCurrency;
import static ch.mvurdorf.platform.utils.FormatUtil.formatDate;

public record SupporterPaymentDto(LocalDate datum,
                                  BigDecimal amount,
                                  String bemerkung,
                                  @Nullable LocalDateTime createdAt,
                                  @Nullable String createdBy) {

    public String description() {
        return "%s: %s".formatted(formatDate(datum),
                                  formatCurrency(amount));
    }
}

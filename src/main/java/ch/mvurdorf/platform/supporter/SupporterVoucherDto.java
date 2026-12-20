package ch.mvurdorf.platform.supporter;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * @param paidWithinMonths the voucher is only accessible with a payment in the last n months (null = no restriction)
 * @param codePrefix       the code-prefix the voucher was created with (together with type identifies its group)
 * @param type             the supporter type the voucher was created for
 */
public record SupporterVoucherDto(String code,
                                  String description,
                                  LocalDate validUntil,
                                  @Nullable LocalDateTime redeemedAt,
                                  @Nullable String redeemedBy,
                                  @Nullable Integer paidWithinMonths,
                                  String codePrefix,
                                  SupporterType type) {
}

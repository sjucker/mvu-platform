package ch.mvurdorf.platform.supporter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Result of scanning a voucher QR code. All fields except {@code status} are null for {@link Status#INVALID}.
 */
public record VoucherRedemptionDto(Status status,
                                   String supporterName,
                                   String description,
                                   String code,
                                   LocalDate validUntil,
                                   LocalDateTime redeemedAt,
                                   String redeemedBy) {

    public enum Status {
        REDEEMED,
        ALREADY_REDEEMED,
        EXPIRED,
        NOT_ELIGIBLE,
        INVALID
    }

    static VoucherRedemptionDto invalid() {
        return new VoucherRedemptionDto(Status.INVALID, null, null, null, null, null, null);
    }

    static VoucherRedemptionDto of(Status status, SupporterDto supporter, SupporterVoucherDto voucher) {
        return new VoucherRedemptionDto(status, supporter.fullName(), voucher.description(), voucher.code(),
                                        voucher.validUntil(), voucher.redeemedAt(), voucher.redeemedBy());
    }
}

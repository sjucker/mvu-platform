package ch.mvurdorf.platform.supporter;

import java.time.LocalDate;

/**
 * A code-prefix of vouchers, as entered when the vouchers were created.
 */
public record VoucherPrefixDto(String prefix, String description, LocalDate validUntil) {

    public String label() {
        return "%s (%s)".formatted(prefix, description);
    }
}

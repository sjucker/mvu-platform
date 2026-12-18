package ch.mvurdorf.platform.supporter;

/**
 * A code-prefix of vouchers, as entered when the vouchers were created.
 */
public record VoucherPrefixDto(String prefix, String description) {

    public String label() {
        return "%s (%s)".formatted(prefix, description);
    }
}

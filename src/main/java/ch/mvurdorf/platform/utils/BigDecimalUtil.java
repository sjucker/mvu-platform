package ch.mvurdorf.platform.utils;

import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.text.DecimalFormat;

import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public class BigDecimalUtil {

    public static String formatBigDecimal(@Nullable BigDecimal number) {
        if (number == null) {
            return "";
        }
        var df = new DecimalFormat("#.#");
        return df.format(number);
    }

}

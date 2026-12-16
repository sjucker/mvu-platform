package ch.mvurdorf.platform.konzerte;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static ch.mvurdorf.platform.utils.FormatUtil.formatDateTime;
import static org.apache.commons.lang3.StringUtils.isBlank;

public record KonzertDto(@Nullable Long id,
                         @Nullable String name,
                         @Nullable LocalDate datum,
                         @Nullable LocalTime zeit,
                         @Nullable String location,
                         @Nullable String description,
                         @Nullable String tenu,
                         List<KonzertEntryDto> entries) {

    public static KonzertDto empty() {
        return new KonzertDto(null, null, null, null, null, null, null, new ArrayList<>());
    }

    public LocalDateTime datumZeit() {
        return LocalDateTime.of(datum, zeit);
    }

    public String dateTimeAndLocation() {
        if (isBlank(location)) {
            return formatDateTime(datumZeit());
        }
        return "%s, %s".formatted(formatDateTime(datumZeit()), location);
    }

    public boolean hasMarschbuchEntry() {
        return entries.stream().anyMatch(e -> e.getMarschbuchNumber() != null);
    }
}

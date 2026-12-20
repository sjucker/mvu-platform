package ch.mvurdorf.platform.events;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static ch.mvurdorf.platform.events.ICalUtil.escapeText;
import static org.assertj.core.api.Assertions.assertThat;

class ICalUtilTest {

    private static final LocalDate DATE = LocalDate.of(2025, 6, 15);
    private static final LocalTime TIME = LocalTime.of(19, 30);

    @Test
    @DisplayName("an empty event list yields a calendar without events")
    void buildIcal_emptyList() {
        var result = ICalUtil.buildIcal(List.of());

        assertThat(lines(result)).contains(
                "BEGIN:VCALENDAR",
                "VERSION:2.0",
                "END:VCALENDAR"
        );
        assertThat(result).doesNotContain("BEGIN:VEVENT");
    }

    @Test
    @DisplayName("an all-day event ends on the following day")
    void buildIcal_allDay() {
        var result = ICalUtil.buildIcal(List.of(event(1L, DATE, null, null, null, "Probe", null, null)));

        assertThat(lines(result)).contains(
                "DTSTART;VALUE=DATE:20250615",
                "DTEND;VALUE=DATE:20250616"
        );
    }

    @Test
    @DisplayName("a multi-day all-day event ends on the day after its to date")
    void buildIcal_allDayMultiDay() {
        var toDate = DATE.plusDays(2);
        var result = ICalUtil.buildIcal(List.of(event(1L, DATE, null, toDate, null, "Lager", null, null)));

        assertThat(lines(result)).contains(
                "DTSTART;VALUE=DATE:20250615",
                "DTEND;VALUE=DATE:20250618"
        );
    }

    @Test
    @DisplayName("a timed event without end time lasts two hours")
    void buildIcal_noEndTime() {
        var result = ICalUtil.buildIcal(List.of(event(1L, DATE, TIME, null, null, "Konzert", null, null)));

        assertThat(lines(result)).contains(
                "DTSTART;TZID=Europe/Zurich:20250615T193000",
                "DTEND;TZID=Europe/Zurich:20250615T213000"
        );
    }

    @Test
    @DisplayName("a timed event ends at its end time")
    void buildIcal_endTime() {
        var endTime = LocalTime.of(21, 45);
        var result = ICalUtil.buildIcal(List.of(event(1L, DATE, TIME, null, endTime, "Konzert", null, null)));

        assertThat(lines(result)).contains(
                "DTSTART;TZID=Europe/Zurich:20250615T193000",
                "DTEND;TZID=Europe/Zurich:20250615T214500"
        );
    }

    @Test
    @DisplayName("a timed event with end date ends on that date")
    void buildIcal_endDate() {
        var toDate = DATE.plusDays(1);
        var endTime = LocalTime.of(0, 30);
        var result = ICalUtil.buildIcal(List.of(event(1L, DATE, TIME, toDate, endTime, "Event", null, null)));

        assertThat(lines(result)).contains(
                "DTSTART;TZID=Europe/Zurich:20250615T193000",
                "DTEND;TZID=Europe/Zurich:20250616T003000"
        );
    }

    @Test
    @DisplayName("the calendar contains the Europe/Zurich VTIMEZONE block")
    void buildIcal_vtimezone() {
        var result = ICalUtil.buildIcal(List.of());

        assertThat(lines(result)).contains(
                "BEGIN:VTIMEZONE",
                "TZID:Europe/Zurich",
                "TZNAME:CET",
                "TZNAME:CEST",
                "END:VTIMEZONE"
        );
    }

    @Test
    @DisplayName("location and description are written when present")
    void buildIcal_locationAndDescription() {
        var result = ICalUtil.buildIcal(List.of(event(1L, DATE, null, null, null, "Probe", "MZH Urdorf", "Bitte pünktlich")));

        assertThat(lines(result)).contains(
                "SUMMARY:Probe",
                "LOCATION:MZH Urdorf",
                "DESCRIPTION:Bitte pünktlich"
        );
    }

    @Test
    @DisplayName("location and description are omitted when absent")
    void buildIcal_noLocationAndDescription() {
        var result = ICalUtil.buildIcal(List.of(event(1L, DATE, null, null, null, "Probe", null, null)));

        assertThat(result).doesNotContain("LOCATION:");
        assertThat(result).doesNotContain("DESCRIPTION:");
    }

    @Test
    @DisplayName("the UID is derived from the event id")
    void buildIcal_uid() {
        var result = ICalUtil.buildIcal(List.of(event(42L, DATE, null, null, null, "Probe", null, null)));

        assertThat(lines(result)).contains("UID:mvu-event-42@mvurdorf.ch");
    }

    @Test
    @DisplayName("the DTSTAMP is present and in UTC")
    void buildIcal_dtstamp() {
        var result = ICalUtil.buildIcal(List.of(event(1L, DATE, null, null, null, "Probe", null, null)));

        assertThat(result).containsPattern("DTSTAMP:\\d{8}T\\d{6}Z");
    }

    @Test
    @DisplayName("commas and semicolons are escaped")
    void escapeText_commaAndSemicolon() {
        assertThat(escapeText("a,b;c")).isEqualTo("a\\,b\\;c");
    }

    @Test
    @DisplayName("backslashes are escaped")
    void escapeText_backslash() {
        assertThat(escapeText("a\\b")).isEqualTo("a\\\\b");
    }

    @Test
    @DisplayName("newlines are escaped")
    void escapeText_newlines() {
        assertThat(escapeText("a\nb")).isEqualTo("a\\nb");
        assertThat(escapeText("a\r\nb")).isEqualTo("a\\nb");
    }

    @Test
    void appendFolded() {
        var sb = new StringBuilder();
        var longValue = "A".repeat(80);
        ICalUtil.appendFolded(sb, "SUMMARY", longValue);

        var lines = lines(sb.toString());
        assertThat(lines[0]).hasSize(75);
        assertThat(lines[1]).startsWith(" ");
    }

    @Test
    void formatDate() {
        assertThat(ICalUtil.formatDate(LocalDate.of(2025, 1, 5))).isEqualTo("20250105");
    }

    @Test
    void formatDateTime() {
        assertThat(ICalUtil.formatDateTime(LocalDate.of(2025, 1, 5), LocalTime.of(9, 5, 3))).isEqualTo("20250105T090503");
    }

    private static String[] lines(String ical) {
        return ical.split("\r\n");
    }

    private static EventDto event(Long id, LocalDate fromDate, LocalTime fromTime,
                                  LocalDate toDate, LocalTime toTime,
                                  String title, String location, String description) {
        return new EventDto(id, fromDate, fromTime, toDate, toTime, false,
                            title, description, location, null, null,
                            EventType.BLUE, false, true, false,
                            null, null, null, null);
    }
}

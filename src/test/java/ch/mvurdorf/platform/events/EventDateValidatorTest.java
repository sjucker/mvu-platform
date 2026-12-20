package ch.mvurdorf.platform.events;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static ch.mvurdorf.platform.events.EventDateValidator.isToDateValid;
import static org.assertj.core.api.Assertions.assertThat;

class EventDateValidatorTest {

    private static final LocalDate DAY = LocalDate.of(2025, 6, 15);
    private static final LocalDate NEXT_DAY = DAY.plusDays(1);
    private static final LocalDate PREVIOUS_DAY = DAY.minusDays(1);
    private static final LocalTime EVENING = LocalTime.of(19, 0);
    private static final LocalTime LATE = LocalTime.of(22, 0);
    private static final LocalTime AFTER_MIDNIGHT = LocalTime.of(2, 0);

    @Test
    @DisplayName("a to time after the from time needs no to date")
    void isToDateValid_toTimeAfter() {
        assertThat(isToDateValid(DAY, EVENING, null, LATE)).isTrue();
    }

    @Test
    @DisplayName("a to time equal to the from time needs no to date")
    void isToDateValid_toTimeEqual() {
        assertThat(isToDateValid(DAY, EVENING, null, EVENING)).isTrue();
    }

    @Test
    @DisplayName("a to time before the from time without to date is invalid")
    void isToDateValid_noToDate() {
        assertThat(isToDateValid(DAY, EVENING, null, AFTER_MIDNIGHT)).isFalse();
    }

    @Test
    @DisplayName("a to time before the from time on the same to date is invalid")
    void isToDateValid_sameToDate() {
        assertThat(isToDateValid(DAY, EVENING, DAY, AFTER_MIDNIGHT)).isFalse();
    }

    @Test
    @DisplayName("a to time before the from time with an earlier to date is invalid")
    void isToDateValid_earlierToDate() {
        assertThat(isToDateValid(DAY, EVENING, PREVIOUS_DAY, AFTER_MIDNIGHT)).isFalse();
    }

    @Test
    @DisplayName("a to time before the from time with a later to date is valid")
    void isToDateValid_laterToDate() {
        assertThat(isToDateValid(DAY, EVENING, NEXT_DAY, AFTER_MIDNIGHT)).isTrue();
    }

    @Test
    @DisplayName("missing times are not judged")
    void isToDateValid_missingTimes() {
        assertThat(isToDateValid(DAY, null, null, AFTER_MIDNIGHT)).isTrue();
        assertThat(isToDateValid(DAY, EVENING, null, null)).isTrue();
        assertThat(isToDateValid(DAY, null, null, null)).isTrue();
    }

    @Test
    @DisplayName("a missing from date is not judged")
    void isToDateValid_missingFromDate() {
        assertThat(isToDateValid(null, EVENING, null, AFTER_MIDNIGHT)).isTrue();
    }
}

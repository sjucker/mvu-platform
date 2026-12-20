package ch.mvurdorf.platform.events;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EventDataDto {
    private @Nullable Long id;
    private boolean trackChanges;
    private @Nullable LocalDate fromDate;
    private @Nullable LocalTime fromTime;
    private @Nullable LocalDate toDate;
    private @Nullable LocalTime toTime;
    private boolean approximately;
    private @Nullable String title;
    private @Nullable String description;
    private @Nullable String location;
    private @Nullable String interna;
    private @Nullable String literature;
    private @Nullable EventType type;
    private boolean infoOnly;
    private boolean relevantForAbsenz;
    private boolean relevantForWebsite;

    public static EventDataDto newEvent() {
        return new EventDataDto(null, false, null, null, null, null, false, null, null, null, null, null, null, false, true, false);
    }

    public static EventDataDto of(EventDto event) {
        return new EventDataDto(event.id(),
                                true,
                                event.fromDate(),
                                event.fromTime(),
                                event.toDate(),
                                event.toTime(),
                                event.approximately(),
                                event.title(),
                                event.description(),
                                event.location(),
                                event.interna(),
                                event.literature(),
                                event.type(),
                                event.infoOnly(),
                                event.relevantForAbsenz(),
                                event.relevantForWebsite());
    }

    public static EventDataDto copy(EventDto event) {
        return new EventDataDto(null, false,
                                event.fromDate(),
                                event.fromTime(),
                                event.toDate(),
                                event.toTime(),
                                event.approximately(),
                                event.title(),
                                event.description(),
                                event.location(),
                                event.interna(),
                                event.literature(),
                                event.type(),
                                event.infoOnly(),
                                event.relevantForAbsenz(),
                                event.relevantForWebsite());
    }
}

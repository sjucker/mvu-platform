package ch.mvurdorf.platform.noten;

import ch.mvurdorf.platform.common.Instrument;
import ch.mvurdorf.platform.common.Stimme;
import org.jspecify.annotations.Nullable;

public record NotenAssignmentDto(Instrument instrument,
                                 @Nullable Stimme stimme) {

    public String getDescription() {
        if (stimme != null) {
            return "%s %s".formatted(instrument.getDescription(), stimme.getDescription());
        } else {
            return instrument.getDescription();
        }
    }

    public static NotenAssignmentDto of(String instrument, String stimme) {
        return new NotenAssignmentDto(Instrument.valueOf(instrument),
                                      Stimme.of(stimme).orElse(null));
    }
}

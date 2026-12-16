package ch.mvurdorf.platform.noten;

import org.jspecify.annotations.Nullable;

import static org.apache.commons.lang3.StringUtils.isNotBlank;

public record KompositionDto(@Nullable Long id,
                             String titel,
                             @Nullable String komponist,
                             @Nullable String arrangeur,
                             @Nullable NotenFormat format,
                             @Nullable String audioSample,
                             @Nullable String comment,
                             int notenCount) {

    public String label() {
        return getLabel(titel, komponist, arrangeur);
    }

    public static String getLabel(String titel, @Nullable String komponist, @Nullable String arrangeur) {
        var label = titel;
        if (isNotBlank(komponist)) {
            label = label + ", " + komponist;
        }
        if (isNotBlank(arrangeur)) {
            label = label + " (arr. " + arrangeur + ")";
        }
        return label;
    }

}

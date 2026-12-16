package ch.mvurdorf.platform.konzerte;

import ch.mvurdorf.platform.noten.KompositionDto;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;

import static java.util.Objects.requireNonNullElse;
import static org.apache.commons.lang3.StringUtils.isNotBlank;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class KonzertEntryDto {
    // either placeholder or komposition details are set
    private @Nullable Integer index;
    private @Nullable BigDecimal marschbuchNumber;
    private @Nullable String placeholder;
    private @Nullable Long kompositionId;
    private @Nullable String kompositionTitel;
    private @Nullable String kompositionKomponist;
    private @Nullable String kompositionArrangeur;
    private @Nullable String kompositionAudioSample;
    private boolean zugabe;
    private @Nullable String additionalInfo;

    public String titel() {
        if (kompositionId != null) {
            return KompositionDto.getLabel(requireNonNullElse(kompositionTitel, ""), kompositionKomponist, kompositionArrangeur);
        } else {
            return "- %s -".formatted(placeholder);
        }
    }

    public boolean isPlaceholderEntry() {
        return isNotBlank(placeholder);
    }
}

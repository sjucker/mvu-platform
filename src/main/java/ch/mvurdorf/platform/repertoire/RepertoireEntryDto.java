package ch.mvurdorf.platform.repertoire;

import ch.mvurdorf.platform.noten.KompositionDto;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;

public record RepertoireEntryDto(Long kompositionId,
                                 String kompositionTitel,
                                 @Nullable String kompositionKomponist,
                                 @Nullable String kompositionArrangeur,
                                 @Nullable String kompositionAudioSample,
                                 @Nullable BigDecimal number) {

    public String label() {
        return KompositionDto.getLabel(kompositionTitel, kompositionKomponist, kompositionArrangeur);
    }
}

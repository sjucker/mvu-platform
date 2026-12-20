package ch.mvurdorf.platform.konzerte;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KonzertEntryDtoTest {

    @Test
    @DisplayName("the title of a komposition includes the composer")
    void titel_komposition() {
        var entry = new KonzertEntryDto();
        entry.setKompositionId(3L);
        entry.setKompositionTitel("Marsch");
        entry.setKompositionKomponist("Fucik");

        assertThat(entry.titel()).isEqualTo("Marsch, Fucik");
        assertThat(entry.isPlaceholderEntry()).isFalse();
    }

    @Test
    @DisplayName("the title of a komposition without title falls back to empty")
    void titel_kompositionWithoutTitle() {
        var entry = new KonzertEntryDto();
        entry.setKompositionId(3L);

        assertThat(entry.titel()).isEmpty();
    }

    @Test
    @DisplayName("the title of a placeholder is the placeholder text between dashes")
    void titel_placeholder() {
        var entry = new KonzertEntryDto();
        entry.setPlaceholder("Pause");

        assertThat(entry.titel()).isEqualTo("- Pause -");
        assertThat(entry.isPlaceholderEntry()).isTrue();
    }
}

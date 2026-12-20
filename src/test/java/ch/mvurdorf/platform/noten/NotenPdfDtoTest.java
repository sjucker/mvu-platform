package ch.mvurdorf.platform.noten;

import ch.mvurdorf.platform.common.Notenschluessel;
import ch.mvurdorf.platform.common.Stimmlage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static ch.mvurdorf.platform.common.Instrument.FLOETE;
import static ch.mvurdorf.platform.common.Instrument.KLARINETTE;
import static ch.mvurdorf.platform.common.Notenschluessel.BASS;
import static ch.mvurdorf.platform.common.Stimme.STIMME_1;
import static ch.mvurdorf.platform.common.Stimme.STIMME_2;
import static ch.mvurdorf.platform.common.Stimmlage.B;
import static org.assertj.core.api.Assertions.assertThat;

class NotenPdfDtoTest {

    private static final List<NotenAssignmentDto> ASSIGNMENTS = List.of(new NotenAssignmentDto(KLARINETTE, STIMME_2),
                                                                        new NotenAssignmentDto(FLOETE, null),
                                                                        new NotenAssignmentDto(KLARINETTE, STIMME_1));

    @Test
    @DisplayName("groups the voices of an instrument in instrument order")
    void description_instrumentOrder() {
        assertThat(dto(null, null).description()).isEqualTo("Flöte, Klarinette 1/2");
    }

    @Test
    @DisplayName("adds pitch and clef when present")
    void description_pitchAndClef() {
        assertThat(dto(B, BASS).description()).isEqualTo("Flöte, Klarinette 1/2 (in B♭, Bassschlüssel)");
        assertThat(dto(B, null).description()).isEqualTo("Flöte, Klarinette 1/2 (in B♭)");
        assertThat(dto(null, BASS).description()).isEqualTo("Flöte, Klarinette 1/2 (Bassschlüssel)");
    }

    private static NotenPdfDto dto(Stimmlage stimmlage, Notenschluessel notenschluessel) {
        return new NotenPdfDto(1L, "Marsch", ASSIGNMENTS, stimmlage, notenschluessel);
    }
}

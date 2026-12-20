package ch.mvurdorf.platform.noten;

import ch.mvurdorf.platform.common.Notenschluessel;
import ch.mvurdorf.platform.common.Stimmlage;
import org.jspecify.annotations.Nullable;

import java.util.List;

public record CreateNotenPdfDto(@Nullable Stimmlage stimmlage,
                                @Nullable Notenschluessel notenschluessel,
                                List<CreateNotenPdfAssignmentDto> assignments,
                                int pageFrom,
                                int pageTo) {
}

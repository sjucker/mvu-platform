package ch.mvurdorf.platform.absenzen;

import ch.mvurdorf.platform.common.AbsenzState;
import ch.mvurdorf.platform.common.Register;
import org.jspecify.annotations.Nullable;

public record AbsenzStatusDto(Long eventId,
                              Long loginId,
                              Register register,
                              String name,
                              @Nullable String remark,
                              AbsenzState status) {
}

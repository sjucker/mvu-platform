package ch.mvurdorf.platform.absenzen;

import ch.mvurdorf.platform.common.AbsenzState;
import ch.mvurdorf.platform.common.Register;
import org.jspecify.annotations.Nullable;

public record AbsenzStatusDto(@Nullable Long eventId,
                              @Nullable Long loginId,
                              Register register,
                              @Nullable String name,
                              @Nullable String remark,
                              @Nullable AbsenzState status) {

    public static AbsenzStatusDto of(Register register) {
        return new AbsenzStatusDto(null, null, register, null, null, null);
    }

    public boolean isRegisterPlaceholder() {
        return loginId == null;
    }

}

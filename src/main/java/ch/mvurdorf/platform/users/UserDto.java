package ch.mvurdorf.platform.users;

import ch.mvurdorf.platform.common.Instrument;
import ch.mvurdorf.platform.common.Register;
import org.jspecify.annotations.Nullable;

import java.util.Set;

public record UserDto(@Nullable Long id,
                      String email,
                      String name,
                      boolean active,
                      Register register,
                      Set<Instrument> instrumentPermissions,
                      boolean sendReminder) {
}

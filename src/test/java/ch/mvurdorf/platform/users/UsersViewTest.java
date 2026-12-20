package ch.mvurdorf.platform.users;

import ch.mvurdorf.platform.security.AuthenticatedUser;
import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static ch.mvurdorf.platform.common.Register.FLOETEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ViewPackages(classes = UsersView.class)
class UsersViewTest extends BrowserlessTest {

    private static final UserDto ACTIVE = new UserDto(1L, "anna@example.com", "Anna", true, FLOETEN, Set.of(), false);
    private static final UserDto INACTIVE = new UserDto(2L, "bea@example.com", "Bea", false, FLOETEN, Set.of(), false);

    private final UsersService usersService = mock(UsersService.class);
    private final AuthenticatedUser authenticatedUser = mock(AuthenticatedUser.class);
    private final List<UserDto> users = new ArrayList<>(List.of(ACTIVE, INACTIVE));

    @Test
    @DisplayName("shows only active users unless the filter is unchecked")
    void usersView_activeFilter() {
        open(false);

        assertThat(test(grid()).size()).isEqualTo(1);
        assertThat(test(grid()).getRow(0)).isEqualTo(ACTIVE);

        test(find(Checkbox.class).withCaption("nur Aktive").single()).click();

        assertThat(test(grid()).size()).isEqualTo(2);
    }

    @Test
    @DisplayName("read user cannot create users")
    void usersView_readUser() {
        open(false);

        assertThat(find(Button.class).withText("Neuer User").all()).isEmpty();
    }

    @Test
    @DisplayName("created user is shown with its password")
    void usersView_userCreated() {
        var created = new UserDto(3L, "cleo@example.com", "Cleo", true, FLOETEN, Set.of(), false);
        when(usersService.create(any())).then(_ -> {
            users.add(created);
            return Optional.of("secret");
        });
        open(true);

        createUser();

        assertThat(test(find(Notification.class).last()).getText()).isEqualTo("User erstellt mit Passwort: secret");
        assertThat(test(grid()).size()).isEqualTo(2);
    }

    @Test
    @DisplayName("failed creation is reported")
    void usersView_creationFails() {
        when(usersService.create(any())).thenReturn(Optional.empty());
        open(true);

        createUser();

        assertThat(test(find(Notification.class).last()).getText()).isEqualTo("User konnte nicht erstellt werden.");
    }

    private void open(boolean writePermission) {
        when(authenticatedUser.hasWritePermission(anyString())).thenReturn(writePermission);
        when(usersService.findAll()).then(_ -> List.copyOf(users));
        UI.getCurrent().add(new UsersView(usersService, authenticatedUser));
    }

    private void createUser() {
        test(find(Button.class).withText("Neuer User").single()).click();
        test(find(EmailField.class).single()).setValue("cleo@example.com");
        test(find(TextField.class).withCaption("Name").single()).setValue("Cleo");
        test(find(Button.class).withText("Speichern").single()).click();
    }

    @SuppressWarnings("unchecked")
    private Grid<UserDto> grid() {
        return find(Grid.class).single();
    }
}

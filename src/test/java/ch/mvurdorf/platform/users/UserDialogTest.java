package ch.mvurdorf.platform.users;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static ch.mvurdorf.platform.common.Instrument.FLOETE;
import static ch.mvurdorf.platform.common.Register.FLOETEN;
import static ch.mvurdorf.platform.common.Register.KLARINETTEN;
import static org.assertj.core.api.Assertions.assertThat;

@ViewPackages(classes = UsersView.class)
class UserDialogTest extends BrowserlessTest {

    private final List<UserDto> saved = new ArrayList<>();

    @Test
    @DisplayName("creates a new active user")
    void create_newUser() {
        UserDialog.create(saved::add);
        assertThat(find(Dialog.class).single().getHeaderTitle()).isEqualTo("User erstellen");

        test(find(EmailField.class).single()).setValue("anna@example.com");
        test(find(TextField.class).withCaption("Name").single()).setValue("Anna");
        register().setValue(KLARINETTEN);
        test(find(Checkbox.class).withCaption("Erinnerung senden").single()).click();
        save();

        assertThat(saved).containsExactly(new UserDto(null, "anna@example.com", "Anna", true, KLARINETTEN, Set.of(), true));
        assertThat(find(Dialog.class).all()).isEmpty();
    }

    @Test
    @DisplayName("edit keeps the id and shows the current values")
    void edit() {
        var user = new UserDto(5L, "bea@example.com", "Bea", false, FLOETEN, Set.of(FLOETE), false);
        UserDialog.edit(user, saved::add);
        assertThat(find(Dialog.class).single().getHeaderTitle()).isEqualTo("User bearbeiten");
        assertThat(register().getValue()).isEqualTo(FLOETEN);

        test(find(TextField.class).withCaption("Name").single()).setValue("Beatrice");
        save();

        assertThat(saved).containsExactly(new UserDto(5L, "bea@example.com", "Beatrice", true, FLOETEN, Set.of(FLOETE), false));
    }

    @Test
    @DisplayName("cancel does not save")
    void create_cancel() {
        UserDialog.create(saved::add);

        test(find(Button.class).withText("Abbrechen").single()).click();

        assertThat(saved).isEmpty();
        assertThat(find(Dialog.class).all()).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private Select<ch.mvurdorf.platform.common.Register> register() {
        return find(Select.class).single();
    }

    private void save() {
        test(find(Button.class).withText("Speichern").single()).click();
    }
}

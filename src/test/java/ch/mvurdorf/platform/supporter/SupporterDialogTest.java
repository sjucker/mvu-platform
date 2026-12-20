package ch.mvurdorf.platform.supporter;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.textfield.TextArea;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ViewPackages(classes = SupporterView.class)
class SupporterDialogTest extends BrowserlessTest {

    private static final SupporterDto SUPPORTER = new SupporterDto(1L, SupporterType.PASSIVMITGLIED, 1000001L, "uuid", "Liebe", "Anna", "Muster",
                                                                   "Bahnhofstrasse", "1", "8902", "Urdorf", "CH", "anna@example.com",
                                                                   null, null, "alt", false, true, null, List.of(), List.of());

    @Test
    @DisplayName("saving returns the edited internal note and no empty payments")
    void show() {
        var results = new ArrayList<SupporterDialog.Result>();
        SupporterDialog.show(SUPPORTER, results::add);
        assertThat(find(Dialog.class).single().getHeaderTitle()).isEqualTo("Anna Muster");

        test(find(TextArea.class).withCaption("Interne Notiz").single()).setValue("neu");
        test(find(Button.class).withText("Speichern").single()).click();

        assertThat(results).containsExactly(new SupporterDialog.Result(List.of(), "neu"));
        assertThat(find(Dialog.class).all()).isEmpty();
    }

    @Test
    void showReadOnly() {
        SupporterDialog.showReadOnly(SUPPORTER);

        assertThat(find(TextArea.class).withCaption("Interne Notiz").single().isReadOnly()).isTrue();
        assertThat(find(Button.class).withText("Speichern").all()).isEmpty();
    }
}

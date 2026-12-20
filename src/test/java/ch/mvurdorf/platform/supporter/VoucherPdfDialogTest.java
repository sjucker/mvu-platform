package ch.mvurdorf.platform.supporter;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static ch.mvurdorf.platform.supporter.SupporterType.GOENNER;
import static ch.mvurdorf.platform.supporter.SupporterType.PASSIVMITGLIED;
import static org.assertj.core.api.Assertions.assertThat;

@ViewPackages(classes = SupporterPortalView.class)
class VoucherPdfDialogTest extends BrowserlessTest {

    private final List<String> exports = new ArrayList<>();
    private Optional<byte[]> exportResult = Optional.of(new byte[]{1, 2, 3});
    private RuntimeException exportFailure;
    private Dialog dialog;

    private final SupporterVoucherPdfService service = new SupporterVoucherPdfService(null, null) {
        @Override
        public List<VoucherPrefixDto> prefixes(SupporterType type) {
            return type == GOENNER
                    ? List.of(new VoucherPrefixDto("jako27", "Jahreskonzert 2027"), new VoucherPrefixDto("fest", "Sommerfest"))
                    : List.of(new VoucherPrefixDto("passiv", "Nur Passivmitglieder"));
        }

        @Override
        public Optional<byte[]> export(String prefix, SupporterType type, Integer paidWithinMonths, boolean postOnly) {
            exports.add("%s/%s/%s/%s".formatted(prefix, type, paidWithinMonths, postOnly));
            if (exportFailure != null) {
                throw exportFailure;
            }
            return exportResult;
        }
    };

    @BeforeEach
    void openDialog() {
        VoucherPdfDialog.show(service);
        // keep a reference, a closed dialog is removed from the UI
        dialog = find(Dialog.class).single();
    }

    @Test
    @DisplayName("offers only the prefixes of the selected type")
    void show_prefixesOfType() {
        assertThat(test(prefix()).getSuggestions()).containsExactly("passiv (Nur Passivmitglieder)");

        test(prefix()).selectItem("passiv (Nur Passivmitglieder)");
        test(type()).selectItem("Gönner");

        assertThat(prefix().getValue()).as("prefix of the other type is cleared").isNull();
        assertThat(test(prefix()).getSuggestions()).containsExactly("jako27 (Jahreskonzert 2027)", "fest (Sommerfest)");
    }

    @Test
    @DisplayName("prefix is required for the export")
    void export_prefixRequired() {
        test(button("PDF erstellen")).click();

        assertThat(prefix().isInvalid()).isTrue();
        assertThat(prefix().getErrorMessage()).isEqualTo("Code-Prefix auswählen");
        assertThat(exports).isEmpty();
        assertThat(dialog.isOpened()).isTrue();
    }

    @Test
    @DisplayName("invalid months are not exported")
    void export_invalidMonths() {
        test(prefix()).selectItem("passiv (Nur Passivmitglieder)");
        test(find(IntegerField.class).single()).setValue(0);

        test(button("PDF erstellen")).click();

        assertThat(exports).isEmpty();
        assertThat(dialog.isOpened()).isTrue();
    }

    @Test
    @DisplayName("exports with the selected options and opens the download")
    void export_allOptions() {
        test(type()).selectItem("Gönner");
        test(prefix()).selectItem("fest (Sommerfest)");
        test(find(IntegerField.class).single()).setValue(12);
        test(find(Checkbox.class).single()).uncheck();

        test(button("PDF erstellen")).click();

        assertThat(exports).containsExactly("fest/GOENNER/12/false");
        assertThat(dialog.isOpened()).as("closed after the download was started").isFalse();
        assertThat(getExecutedJavaScript().getExecutions())
                .as("the download is opened in a new tab")
                .anySatisfy(execution -> assertThat(execution.toString()).contains("methodName=open", "VAADIN/dynamic/resource/", "_blank"));
    }

    @Test
    @DisplayName("exports with the default options")
    void export_defaults() {
        test(prefix()).selectItem("passiv (Nur Passivmitglieder)");

        test(button("PDF erstellen")).click();

        assertThat(exports).containsExactly("passiv/%s/null/true".formatted(PASSIVMITGLIED));
    }

    @Test
    @DisplayName("shows a notification when no vouchers are found")
    void export_nothingFound() {
        exportResult = Optional.empty();
        test(prefix()).selectItem("passiv (Nur Passivmitglieder)");

        test(button("PDF erstellen")).click();

        assertThat(test(find(Notification.class).last()).getText()).isEqualTo("Keine Gutscheine gefunden");
        assertThat(dialog.isOpened()).isTrue();
    }

    @Test
    @DisplayName("shows a notification when the export fails")
    void export_fails() {
        exportFailure = new IllegalStateException("boom");
        test(prefix()).selectItem("passiv (Nur Passivmitglieder)");

        test(button("PDF erstellen")).click();

        assertThat(test(find(Notification.class).last()).getText()).isEqualTo("Export fehlgeschlagen...");
        assertThat(dialog.isOpened()).isTrue();
    }

    @Test
    @DisplayName("cancel closes the dialog without exporting")
    void show_cancel() {
        test(button("Abbrechen")).click();

        assertThat(dialog.isOpened()).isFalse();
        assertThat(exports).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private ComboBox<VoucherPrefixDto> prefix() {
        return find(ComboBox.class).single();
    }

    @SuppressWarnings("unchecked")
    private Select<SupporterType> type() {
        return find(Select.class).single();
    }

    private Button button(String text) {
        return find(Button.class).withText(text).single();
    }
}

package ch.mvurdorf.platform.supporter;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static ch.mvurdorf.platform.supporter.SupporterType.GOENNER;
import static ch.mvurdorf.platform.supporter.SupporterType.PASSIVMITGLIED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VouchersDialogTest {

    private static final LocalDate VALID_UNTIL = LocalDate.of(2027, 6, 30);

    private final SupporterService service = mock(SupporterService.class);
    private final List<Boolean> callbacks = new ArrayList<>();
    private VouchersDialog dialog;
    private TextField prefix;

    @BeforeEach
    void setUp() {
        UI.setCurrent(new UI());
        when(service.voucherPrefixExists("bar", PASSIVMITGLIED)).thenReturn(true);
        dialog = VouchersDialog.create(service, callbacks::add);
        prefix = find(TextField.class).filter(field -> "Code-Prefix".equals(field.getLabel())).findFirst().orElseThrow();
        find(DatePicker.class).findFirst().orElseThrow().setValue(VALID_UNTIL);
    }

    @AfterEach
    void tearDown() {
        UI.setCurrent(null);
    }

    @Test
    @DisplayName("prefix is required")
    void create_prefixRequired() {
        save();
        assertRejected("Code-Prefix eingeben");
        prefix.setValue("  ");
        save();
        assertRejected("Code-Prefix eingeben");
    }

    @Test
    @DisplayName("prefix must not be used yet for the selected type")
    @SuppressWarnings("unchecked")
    void create_prefixInUse() {
        prefix.setValue(" bar ");
        save();
        assertRejected("Code-Prefix wird für Passivmitglied bereits verwendet");

        find(Select.class).findFirst().orElseThrow().setValue(GOENNER);
        assertThat(prefix.isInvalid()).as("revalidated when the type changes").isFalse();
        save();
        verify(service).createVouchers("bar", "", VALID_UNTIL, GOENNER, null);
        assertThat(callbacks).containsExactly(true);
    }

    private void assertRejected(String message) {
        assertThat(prefix.isInvalid()).isTrue();
        assertThat(prefix.getErrorMessage()).isEqualTo(message);
        verify(service, never()).createVouchers(any(), any(), any(), any(), any());
        assertThat(callbacks).isEmpty();
    }

    private void save() {
        dialog.getFooter().getElement().getChildren()
              .flatMap(element -> element.getComponent().stream())
              .filter(Button.class::isInstance).map(Button.class::cast)
              .filter(button -> "Speichern".equals(button.getText()))
              .findFirst().orElseThrow().click();
    }

    private <T extends Component> Stream<T> find(Class<T> type) {
        return descendants(dialog).filter(type::isInstance).map(type::cast);
    }

    private static Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component), component.getChildren().flatMap(VouchersDialogTest::descendants));
    }
}

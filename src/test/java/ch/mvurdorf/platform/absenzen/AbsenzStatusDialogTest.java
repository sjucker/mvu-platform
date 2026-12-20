package ch.mvurdorf.platform.absenzen;

import ch.mvurdorf.platform.common.AbsenzState;
import ch.mvurdorf.platform.common.Register;
import ch.mvurdorf.platform.security.AuthenticatedUser;
import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.Icon;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static ch.mvurdorf.platform.common.AbsenzState.NEGATIVE;
import static ch.mvurdorf.platform.common.AbsenzState.POSITIVE;
import static ch.mvurdorf.platform.common.AbsenzState.UNKNOWN;
import static ch.mvurdorf.platform.common.Register.FLOETEN;
import static ch.mvurdorf.platform.common.Register.KLARINETTEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ViewPackages(classes = AbsenzenView.class)
class AbsenzStatusDialogTest extends BrowserlessTest {

    private static final long EVENT_ID = 7L;

    private final AbsenzenService absenzenService = mock(AbsenzenService.class);
    private final AuthenticatedUser authenticatedUser = mock(AuthenticatedUser.class);
    private final AtomicInteger callbacks = new AtomicInteger();

    @Test
    @DisplayName("groups members by register in register order")
    void show_groupedByRegister() {
        // registers come unsorted from the service and are shown in enum order, each with a header row
        statuses(Map.of(KLARINETTEN, List.of(status(2L, KLARINETTEN, "Bea", null, UNKNOWN)),
                        FLOETEN, List.of(status(1L, FLOETEN, "Anna", "krank", NEGATIVE))));
        open(false);

        var grid = test(grid());
        assertThat(grid.size()).isEqualTo(4);
        assertThat(row(0)).containsExactly("Flöten", "", "", "");
        assertThat(row(1)).containsExactly("", "Anna", "krank", NEGATIVE.getDescription());
        assertThat(row(2)).containsExactly("Klarinetten", "", "", "");
        assertThat(row(3)).containsExactly("", "Bea", "", UNKNOWN.getDescription());
    }

    @Test
    @DisplayName("write user can only set a status a member does not have yet")
    void show_writeUser() {
        statuses(Map.of(FLOETEN, List.of(status(1L, FLOETEN, "Anna", null, NEGATIVE))));
        open(true);

        var grid = test(grid());
        // columns: register, thumbs down, thumbs up, name, ...
        assertThat(grid.renderCellComponent(0, 1)).isInstanceOf(Div.class);
        assertThat(grid.renderCellComponent(0, 2)).isInstanceOf(Div.class);
        assertThat(grid.renderCellComponent(1, 1)).isInstanceOf(Div.class);
        assertThat(grid.renderCellComponent(1, 2)).isInstanceOf(Icon.class);
    }

    @Test
    @DisplayName("clicking a status icon stores it and reloads the grid")
    void show_setStatus() {
        var before = Map.of(FLOETEN, List.of(status(1L, FLOETEN, "Anna", null, UNKNOWN)));
        var after = Map.of(FLOETEN, List.of(status(1L, FLOETEN, "Anna", null, POSITIVE)));
        when(absenzenService.findAbsenzenStatusByEvent(EVENT_ID)).thenReturn(before, after);
        open(true);

        click(test(grid()).renderCellComponent(1, 2));

        verify(absenzenService).upsert(EVENT_ID, 1L, POSITIVE);
        assertThat(row(1)).last().isEqualTo(POSITIVE.getDescription());
        assertThat(test(grid()).renderCellComponent(1, 2)).isInstanceOf(Div.class);
    }

    @Test
    @DisplayName("closing runs the callback")
    void show_close() {
        statuses(Map.of());
        open(false);

        test(find(Button.class).withText("Schliessen").single()).click();

        assertThat(callbacks).hasValue(1);
        assertThat(find(Dialog.class).all()).isEmpty();
    }

    private void open(boolean writePermission) {
        when(authenticatedUser.hasWritePermission(anyString())).thenReturn(writePermission);
        AbsenzStatusDialog.show(absenzenService, authenticatedUser,
                                new EventAbsenzSummaryDto(EVENT_ID, LocalDate.of(2027, 3, 4), "Probe", 0, 0),
                                callbacks::incrementAndGet);
        assertThat(find(Dialog.class).single().getHeaderTitle()).isEqualTo("Probe vom 04.03.2027");
    }

    private void statuses(Map<Register, List<AbsenzStatusDto>> statuses) {
        when(absenzenService.findAbsenzenStatusByEvent(EVENT_ID)).thenReturn(statuses);
    }

    private static AbsenzStatusDto status(Long loginId, Register register, String name, String remark, AbsenzState state) {
        return new AbsenzStatusDto(EVENT_ID, loginId, register, name, remark, state);
    }

    @SuppressWarnings("unchecked")
    private Grid<Object> grid() {
        return find(Grid.class).single();
    }

    /**
     * The text columns of a row (register, name, remark, status), skipping the icon columns of write users.
     */
    private List<String> row(int row) {
        var grid = test(grid());
        var columns = grid().getColumns().size();
        return List.of(grid.getCellText(row, 0),
                       grid.getCellText(row, columns - 3),
                       grid.getCellText(row, columns - 2),
                       // the status column uses a component renderer, which the grid renders only on demand
                       grid.renderCellComponent(row, columns - 1).getElement().getTextRecursively());
    }

    private void click(Component icon) {
        ComponentUtil.fireEvent(icon, new ClickEvent<>(icon));
    }
}

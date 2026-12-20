package ch.mvurdorf.platform.konzerte;

import ch.mvurdorf.platform.konzerte.KonzerteService.KonzerteFilter;
import ch.mvurdorf.platform.noten.KompositionService;
import ch.mvurdorf.platform.security.AuthenticatedUser;
import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.data.provider.DataProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static ch.mvurdorf.platform.utils.DateUtil.today;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ViewPackages(classes = KonzerteView.class)
class KonzerteViewTest extends BrowserlessTest {

    // columns of a write user: edit, delete, name, ...
    private static final int EDIT_COLUMN = 0;
    private static final int DELETE_COLUMN = 1;

    private final KonzerteService konzerteService = mock(KonzerteService.class);
    private final AuthenticatedUser authenticatedUser = mock(AuthenticatedUser.class);
    private final List<KonzertDto> konzerte = new ArrayList<>();

    @Test
    @DisplayName("a past concert cannot be deleted")
    void delete_pastKonzert() {
        konzerte.add(konzert(1L, "Jahreskonzert 2020", -400));
        open(true);

        clickIcon(0, DELETE_COLUMN);

        assertThat(test(find(Notification.class).last()).getText()).isEqualTo("Vergangene Konzerte können nicht gelöscht werden.");
        assertThat(find(ConfirmDialog.class).all()).isEmpty();
        verify(konzerteService, never()).delete(konzerte.getFirst());
    }

    @Test
    @DisplayName("a future concert is deleted after confirmation and the grid is refreshed")
    void delete_futureKonzert() {
        var konzert = konzert(2L, "Jahreskonzert 2028", 400);
        konzerte.add(konzert);
        doAnswer(_ -> konzerte.remove(konzert)).when(konzerteService).delete(konzert);
        open(true);

        clickIcon(0, DELETE_COLUMN);
        var confirm = find(ConfirmDialog.class).single();
        assertThat(confirm.isOpened()).isTrue();
        test(confirm).confirm();

        verify(konzerteService).delete(konzert);
        assertThat(test(grid()).size()).isZero();
    }

    @Test
    @DisplayName("the edit icon and the add button open the concert dialog")
    void konzerteView_openDialog() {
        konzerte.add(konzert(2L, "Jahreskonzert 2028", 400));
        open(true);

        clickIcon(0, EDIT_COLUMN);
        assertThat(find(Dialog.class).single().isOpened()).isTrue();
        find(Dialog.class).single().close();

        test(find(Button.class).withText("Konzert").single()).click();
        assertThat(find(Dialog.class).single().isOpened()).isTrue();
    }

    @Test
    @DisplayName("a read user sees the concerts but cannot add, edit or delete them")
    void konzerteView_readUser() {
        konzerte.add(konzert(1L, "Jahreskonzert 2028", 400));
        open(false);

        assertThat(find(Button.class).withText("Konzert").all()).isEmpty();
        assertThat(grid().getColumns()).hasSize(4);
        assertThat(test(grid()).getRow(0).name()).isEqualTo("Jahreskonzert 2028");
    }

    private void open(boolean writePermission) {
        when(authenticatedUser.hasWritePermission(anyString())).thenReturn(writePermission);
        when(konzerteService.dataProvider()).thenReturn(
                DataProvider.<KonzertDto, KonzerteFilter>fromFilteringCallbacks(query -> konzerte.stream().skip(query.getOffset()).limit(query.getLimit()),
                                                                              _ -> konzerte.size())
                            .withConfigurableFilter());
        UI.getCurrent().add(new KonzerteView(konzerteService, mock(KompositionService.class), authenticatedUser));
    }

    private void clickIcon(int row, int column) {
        var icon = test(grid()).renderCellComponent(row, column);
        // the icon reacts only to clicks from the browser
        ComponentUtil.fireEvent(icon, new ClickEvent<>(icon, true, 0, 0, 0, 0, 1, 0, false, false, false, false));
    }

    private static KonzertDto konzert(Long id, String name, int daysFromToday) {
        return new KonzertDto(id, name, today().plusDays(daysFromToday), LocalTime.of(20, 0), "Urdorf", null, null, List.of());
    }

    @SuppressWarnings("unchecked")
    private Grid<KonzertDto> grid() {
        return find(Grid.class).single();
    }
}

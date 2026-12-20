package ch.mvurdorf.platform.noten;

import ch.mvurdorf.platform.config.PlatformProperties;
import ch.mvurdorf.platform.security.AuthenticatedUser;
import ch.mvurdorf.platform.service.StorageService;
import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.data.provider.DataProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static ch.mvurdorf.platform.noten.NotenFormat.MARSCHBUCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ViewPackages(classes = NotenView.class)
class NotenViewTest extends BrowserlessTest {

    // columns of a write user: upload, download, edit, delete, ...
    private static final int DELETE_COLUMN = 3;
    private static final KompositionDto KOMPOSITION = new KompositionDto(4L, "Florentiner", "Fucik", null, MARSCHBUCH, null, null, 2);

    private final KompositionService kompositionService = mock(KompositionService.class);
    private final AuthenticatedUser authenticatedUser = mock(AuthenticatedUser.class);

    @Test
    @DisplayName("deleting names everything that is removed with the Komposition and deletes it after confirmation")
    void delete_withUsage() {
        when(kompositionService.findUsage(4L)).thenReturn(new KompositionUsageDto(2, 1, 0, 0));
        open(true);

        clickDelete();
        var confirm = find(ConfirmDialog.class).single();
        assertThat(test(confirm).getText()).isEqualTo("Zusammen mit der Komposition wird unwiderruflich gelöscht: 2 Noten-PDFs, 1 Konzert-Programm. Sicher?");
        test(confirm).confirm();

        verify(kompositionService).delete(4L);
    }

    @Test
    @DisplayName("deleting an unused Komposition only asks for confirmation and can be cancelled")
    void delete_unused() {
        when(kompositionService.findUsage(4L)).thenReturn(new KompositionUsageDto(0, 0, 0, 0));
        open(true);

        clickDelete();
        var confirm = find(ConfirmDialog.class).single();
        assertThat(test(confirm).getText()).isEqualTo("Die Komposition wird unwiderruflich gelöscht. Sicher?");
        test(confirm).cancel();

        verify(kompositionService, never()).delete(4L);
    }

    @Test
    @DisplayName("creating a share link needs a selected Komposition")
    void notenView_shareLinkWithoutSelection() {
        open(true);

        test(find(Button.class).withText("Freigabe-Link erstellen").single()).click();

        assertThat(test(find(Notification.class).last()).getText()).isEqualTo("Bitte mindestens eine Komposition auswählen.");
    }

    @Test
    @DisplayName("a read user can neither add, share nor delete Kompositionen")
    void notenView_readUser() {
        open(false);

        assertThat(find(Button.class).all()).isEmpty();
        assertThat(test(grid()).getRow(0)).isEqualTo(KOMPOSITION);
        assertThat(grid().getColumns()).hasSize(9);
    }

    private void open(boolean writePermission) {
        when(authenticatedUser.hasWritePermission(anyString())).thenReturn(writePermission);
        when(kompositionService.dataProvider()).thenReturn(
                DataProvider.<KompositionDto, String>fromFilteringCallbacks(query -> List.of(KOMPOSITION).stream().skip(query.getOffset()).limit(query.getLimit()),
                                                                          _ -> 1)
                            .withConfigurableFilter());
        UI.getCurrent().add(new NotenView(mock(NotenService.class), mock(StorageService.class), kompositionService,
                                          mock(NotenPdfUploadService.class), mock(ShareableLinkService.class),
                                          new PlatformProperties("https://platform", "https://support", false, null),
                                          authenticatedUser));
    }

    private void clickDelete() {
        var icon = test(grid()).renderCellComponent(0, DELETE_COLUMN);
        // the icon reacts only to clicks from the browser
        ComponentUtil.fireEvent(icon, new ClickEvent<>(icon, true, 0, 0, 0, 0, 1, 0, false, false, false, false));
    }

    @SuppressWarnings("unchecked")
    private Grid<KompositionDto> grid() {
        return find(Grid.class).single();
    }
}

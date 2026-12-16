package ch.mvurdorf.platform.noten;

import ch.mvurdorf.platform.config.PlatformProperties;
import ch.mvurdorf.platform.home.NotenDownloadDialog;
import ch.mvurdorf.platform.security.AuthenticatedUser;
import ch.mvurdorf.platform.service.StorageService;
import ch.mvurdorf.platform.ui.LocalizedEnumRenderer;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.util.ArrayList;
import java.util.Set;

import static ch.mvurdorf.platform.security.LoginService.NOTEN_GROUP;
import static ch.mvurdorf.platform.ui.RendererUtil.clickableIcon;
import static ch.mvurdorf.platform.ui.RendererUtil.externalLink;
import static com.vaadin.flow.component.grid.ColumnTextAlign.END;
import static com.vaadin.flow.component.grid.Grid.SelectionMode.MULTI;
import static com.vaadin.flow.component.icon.VaadinIcon.EDIT;
import static com.vaadin.flow.component.icon.VaadinIcon.FILE_SOUND;
import static com.vaadin.flow.component.icon.VaadinIcon.MUSIC;
import static com.vaadin.flow.component.icon.VaadinIcon.TRASH;
import static com.vaadin.flow.component.icon.VaadinIcon.UPLOAD;
import static com.vaadin.flow.data.value.ValueChangeMode.TIMEOUT;
import static java.util.Objects.requireNonNull;
import static org.vaadin.lineawesome.LineAwesomeIconUrl.MUSIC_SOLID;

@PageTitle("Noten")
@Route("noten")
@RolesAllowed({NOTEN_GROUP})
@Menu(order = 5, icon = MUSIC_SOLID)
public class NotenView extends VerticalLayout {

    private final NotenService notenService;
    private final StorageService storageService;
    private final KompositionService kompositionService;
    private final NotenPdfUploadService notenPdfUploadService;
    private final ShareableLinkService shareableLinkService;
    private final PlatformProperties platformProperties;
    private final AuthenticatedUser authenticatedUser;

    private HorizontalLayout controls;
    private Grid<KompositionDto> grid;
    private ConfigurableFilterDataProvider<KompositionDto, Void, String> dataProvider;

    public NotenView(NotenService notenService,
                     StorageService storageService,
                     KompositionService kompositionService,
                     NotenPdfUploadService notenPdfUploadService,
                     ShareableLinkService shareableLinkService,
                     PlatformProperties platformProperties,
                     AuthenticatedUser authenticatedUser) {
        this.notenService = notenService;
        this.storageService = storageService;
        this.kompositionService = kompositionService;
        this.notenPdfUploadService = notenPdfUploadService;
        this.shareableLinkService = shareableLinkService;
        this.platformProperties = platformProperties;
        this.authenticatedUser = authenticatedUser;

        setSizeFull();
        createControls();
        createGrid();
        add(controls, grid);
    }

    private void createGrid() {
        grid = new Grid<>();
        grid.setSelectionMode(MULTI);
        dataProvider = kompositionService.dataProvider();
        grid.setDataProvider(dataProvider);

        grid.addColumn(clickableIcon(UPLOAD, dto -> NotenPdfUploadDialog.show(notenPdfUploadService, dto, uploaded -> refreshItemIfNeeded(dto, uploaded)), "Noten-Upload")).setWidth("60px").setFlexGrow(0);
        grid.addColumn(clickableIcon(MUSIC, dto -> NotenDownloadDialog.show(notenService, storageService, Set.of(), requireNonNull(dto.id()), dto.titel(), authenticatedUser.hasWritePermission(NOTEN_GROUP)), "Noten-Download")).setWidth("60px").setFlexGrow(0);
        grid.addColumn(clickableIcon(EDIT, this::edit, "Bearbeiten")).setWidth("60px").setFlexGrow(0);
        if (authenticatedUser.hasWritePermission(NOTEN_GROUP)) {
            grid.addColumn(clickableIcon(TRASH, this::delete, "Löschen")).setWidth("60px").setFlexGrow(0);
        }
        grid.addColumn(KompositionDto::notenCount).setHeader("# Noten").setTextAlign(END).setWidth("90px").setFlexGrow(0);
        grid.addColumn(KompositionDto::titel).setHeader("Titel");
        grid.addColumn(KompositionDto::komponist).setHeader("Komponist");
        grid.addColumn(KompositionDto::arrangeur).setHeader("Arrangeur");
        grid.addColumn(new LocalizedEnumRenderer<>(KompositionDto::format)).setHeader("Format");
        grid.addColumn(externalLink(FILE_SOUND, KompositionDto::audioSample, "Hörprobe")).setHeader("Hörprobe");
        grid.addItemDoubleClickListener(event -> edit(event.getItem()));
    }

    private void refreshItemIfNeeded(KompositionDto dto, Boolean uploaded) {
        if (uploaded) {
            dataProvider.refreshAll();
        }
    }

    private void delete(KompositionDto item) {
        var usage = kompositionService.findUsage(requireNonNull(item.id()));
        var message = usage.isEmpty()
                ? "Die Komposition wird unwiderruflich gelöscht. Sicher?"
                : "Zusammen mit der Komposition wird unwiderruflich gelöscht: %s. Sicher?".formatted(usage.description());
        new ConfirmDialog("%s löschen?".formatted(item.label()), message,
                          "Löschen",
                          _ -> {
                              kompositionService.delete(requireNonNull(item.id()));
                              grid.deselect(item);
                              dataProvider.refreshAll();
                          },
                          "Abbrechen",
                          _ -> {
                          })
                .open();
    }

    private void edit(KompositionDto item) {
        KompositionDialog.show(item, kompositionDto -> {
            kompositionService.update(kompositionDto);
            dataProvider.refreshAll();
        });
    }

    private void createControls() {
        controls = new HorizontalLayout();
        if (authenticatedUser.hasWritePermission(NOTEN_GROUP)) {
            controls.add(new Button("Komposition hinzufügen", _ -> KompositionDialog.show(kompositionDto -> {
                kompositionService.insert(kompositionDto);
                dataProvider.refreshAll();
            })));

            controls.add(new Button("Freigabe-Link erstellen", _ -> {
                var selected = grid.getSelectedItems();
                if (selected.isEmpty()) {
                    Notification.show("Bitte mindestens eine Komposition auswählen.");
                } else {
                    ShareableLinkDialog.show(shareableLinkService, platformProperties, new ArrayList<>(selected));
                }
            }));

            controls.add(new Button("Duplikate suchen", _ -> NotenDuplicatesDialog.show(notenService, storageService, deleted -> {
                if (deleted) {
                    dataProvider.refreshAll();
                }
            })));
        }

        var filter = new TextField(event -> dataProvider.setFilter(event.getValue()));
        filter.setPlaceholder("Filter");
        filter.setValueChangeMode(TIMEOUT);
        filter.setClearButtonVisible(true);
        controls.add(filter);
    }
}

package ch.mvurdorf.platform.konzerte;

import ch.mvurdorf.platform.noten.KompositionDto;
import ch.mvurdorf.platform.noten.KompositionService;
import ch.mvurdorf.platform.ui.CheckboxRenderer;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Duration;

import static ch.mvurdorf.platform.ui.ComponentUtil.datePicker;
import static ch.mvurdorf.platform.ui.ComponentUtil.primaryButton;
import static ch.mvurdorf.platform.ui.ComponentUtil.secondaryButton;
import static ch.mvurdorf.platform.ui.ComponentUtil.tertiaryButton;
import static ch.mvurdorf.platform.ui.ComponentUtil.timePicker;
import static ch.mvurdorf.platform.ui.RendererUtil.clickableIcon;
import static ch.mvurdorf.platform.ui.RendererUtil.icon;
import static com.vaadin.flow.component.ModalityMode.STRICT;
import static com.vaadin.flow.component.Unit.PIXELS;
import static com.vaadin.flow.component.grid.ColumnTextAlign.CENTER;
import static com.vaadin.flow.component.grid.GridVariant.LUMO_COLUMN_BORDERS;
import static com.vaadin.flow.component.grid.GridVariant.LUMO_ROW_STRIPES;
import static com.vaadin.flow.component.grid.dnd.GridDropLocation.BELOW;
import static com.vaadin.flow.component.grid.dnd.GridDropMode.BETWEEN;
import static com.vaadin.flow.component.icon.VaadinIcon.ARROWS_LONG_V;
import static com.vaadin.flow.component.icon.VaadinIcon.TRASH;
import static com.vaadin.flow.component.notification.Notification.Position.TOP_CENTER;
import static org.apache.commons.lang3.StringUtils.defaultString;

@Slf4j
public class KonzertDialog extends Dialog {

    private final KonzerteService konzerteService;
    private final KompositionService kompositionService;

    private @Nullable KonzertEntryDto draggedItem;

    private KonzertDialog(KonzerteService konzerteService, KompositionService kompositionService) {
        this.konzerteService = konzerteService;
        this.kompositionService = kompositionService;
    }

    public static void edit(KonzerteService konzerteService, KompositionService kompositionService, KonzertDto dto, Runnable onSuccess) {
        var dialog = new KonzertDialog(konzerteService, kompositionService);
        dialog.init(dto, onSuccess);
        dialog.setModality(STRICT);
        dialog.setResizable(true);
        dialog.setCloseOnOutsideClick(false);
        dialog.setMinWidth("66%");
        dialog.open();
    }

    public static void create(KonzerteService konzerteService, KompositionService kompositionService, Runnable onSuccess) {
        edit(konzerteService, kompositionService, KonzertDto.empty(), onSuccess);
    }

    private void init(KonzertDto dto, Runnable onSuccess) {
        setHeaderTitle("Neues Konzert");

        var content = new VerticalLayout();
        content.setSizeFull();
        content.setPadding(false);

        var formLayout = new FormLayout();
        formLayout.setColumnSpacing(16, PIXELS);
        formLayout.setRowSpacing(4, PIXELS);
        formLayout.setLabelWidth(80, PIXELS);

        var name = new TextField();
        name.setWidthFull();
        name.setRequired(true);
        name.setValue(defaultString(dto.name()));
        formLayout.addFormItem(name, "Titel");

        var location = new TextField();
        location.setWidthFull();
        location.setValue(defaultString(dto.location()));
        formLayout.addFormItem(location, "Ort");

        var datum = datePicker();
        datum.setWidthFull();
        datum.setValue(dto.datum());
        datum.setRequired(true);
        formLayout.addFormItem(datum, "Datum");

        var zeit = timePicker();
        zeit.setWidthFull();
        zeit.setStep(Duration.ofMinutes(15));
        zeit.setValue(dto.zeit());
        zeit.setRequired(true);
        formLayout.addFormItem(zeit, "Zeit");

        var description = new TextArea();
        description.setWidthFull();
        description.setValue(defaultString(dto.description()));
        formLayout.addFormItem(description, "Details");
        formLayout.setColspan(description, 2);

        var tenu = new TextField();
        tenu.setWidthFull();
        tenu.setValue(defaultString(dto.tenu()));
        formLayout.addFormItem(tenu, "Tenü");
        formLayout.setColspan(tenu, 2);

        var kompositionSelection = new ComboBox<KompositionDto>();
        kompositionSelection.setPlaceholder("Komposition");
        kompositionSelection.setItems(kompositionService.findAllSorted());
        kompositionSelection.setItemLabelGenerator(KompositionDto::label);
        kompositionSelection.setWidthFull();

        var zugabe = new Checkbox("Zugabe?", false);

        var entriesGrid = new Grid<KonzertEntryDto>();
        var entriesDataView = entriesGrid.setItems(dto.entries());
        entriesGrid.setSizeFull();
        entriesGrid.addThemeVariants(LUMO_COLUMN_BORDERS, LUMO_ROW_STRIPES);

        Binder<KonzertEntryDto> editorBinder = new Binder<>(KonzertEntryDto.class);
        entriesGrid.getEditor().setBinder(editorBinder);

        var additionalInfoField = new TextField();
        additionalInfoField.setWidthFull();
        editorBinder.forField(additionalInfoField).bind(KonzertEntryDto::getAdditionalInfo, KonzertEntryDto::setAdditionalInfo);

        entriesGrid.addColumn(icon(ARROWS_LONG_V)).setTextAlign(CENTER).setWidth("60px").setFlexGrow(0);
        entriesGrid.addColumn(KonzertEntryDto::titel).setHeader("Titel").setFlexGrow(1);

        var additionalInfoColumn = entriesGrid.addColumn(KonzertEntryDto::getAdditionalInfo).setHeader("Zusatzinfo").setFlexGrow(1);
        additionalInfoColumn.setEditorComponent(additionalInfoField);

        entriesGrid.addColumn(new CheckboxRenderer<>(KonzertEntryDto::isZugabe)).setHeader("Zugabe").setWidth("90px").setFlexGrow(0);
        entriesGrid.addColumn(clickableIcon(TRASH, entriesDataView::removeItem)).setTextAlign(CENTER).setWidth("60px").setFlexGrow(0);
        entriesGrid.setAllRowsVisible(true);
        entriesGrid.setMinHeight("400px");
        entriesGrid.setRowsDraggable(true);

        entriesGrid.addItemDoubleClickListener(e -> {
            if (!e.getItem().isPlaceholderEntry()) {
                entriesGrid.getEditor().editItem(e.getItem());
            }
        });

        entriesGrid.addDragStartListener(e -> {
            draggedItem = e.getDraggedItems().getFirst();
            entriesGrid.setDropMode(BETWEEN);
        });

        entriesGrid.addDropListener(e -> {
            var targetItem = e.getDropTargetItem().orElse(null);
            var dropLocation = e.getDropLocation();

            var draggedItem = this.draggedItem;
            if (draggedItem == null || targetItem == null || draggedItem.equals(targetItem))
                return;

            entriesDataView.removeItem(draggedItem);

            if (dropLocation == BELOW) {
                entriesDataView.addItemAfter(draggedItem, targetItem);
            } else {
                entriesDataView.addItemBefore(draggedItem, targetItem);
            }
        });

        entriesGrid.addDragEndListener(_ -> {
            draggedItem = null;
            entriesGrid.setDropMode(null);
        });

        var additionalInfo = new TextField();
        additionalInfo.setPlaceholder("Zusatzinfo");
        additionalInfo.setWidthFull();

        var addButton = secondaryButton("Hinzufügen",
                                        () -> kompositionSelection.getOptionalValue()
                                                                  .ifPresent(selection -> {
                                                                      entriesDataView.addItem(new KonzertEntryDto(null, null, null,
                                                                                                                  selection.id(),
                                                                                                                  selection.titel(),
                                                                                                                  selection.komponist(),
                                                                                                                  selection.arrangeur(),
                                                                                                                  selection.audioSample(),
                                                                                                                  zugabe.getValue(),
                                                                                                                  additionalInfo.getValue()));
                                                                      kompositionSelection.clear();
                                                                      additionalInfo.clear();
                                                                  }));

        var kompositionSelectionControls = new HorizontalLayout(kompositionSelection, zugabe, addButton);
        kompositionSelectionControls.setAlignItems(Alignment.CENTER);
        kompositionSelectionControls.setWidthFull();
        kompositionSelectionControls.setPadding(false);

        var placeholder = new TextField();
        placeholder.setPlaceholder("Platzhalter");
        placeholder.setWidthFull();

        var addPlaceholderButton = secondaryButton("Platzhalter hinzufügen",
                                                   () -> placeholder.getOptionalValue()
                                                                    .ifPresent(value -> {
                                                                        entriesDataView.addItem(new KonzertEntryDto(null, null, value, null, null, null, null, null, false, null));
                                                                        placeholder.clear();
                                                                    }));
        var placeholderControls = new HorizontalLayout(placeholder, addPlaceholderButton);
        placeholderControls.setWidthFull();

        content.add(formLayout, new Hr(), kompositionSelectionControls, additionalInfo, new Hr(), placeholderControls, new Hr(), entriesGrid);

        add(content);

        getFooter().add(tertiaryButton("Abbrechen", this::close));
        getFooter().add(primaryButton("Speichern", () -> {
            if (name.isEmpty() || datum.isEmpty() || zeit.isEmpty()) {
                Notification.show("Es gibt Validierungsfehler!", 3000, TOP_CENTER);
                return;
            }

            konzerteService.upsert(new KonzertDto(dto.id(),
                                                  name.getValue(),
                                                  datum.getValue(),
                                                  zeit.getValue(),
                                                  location.getValue(),
                                                  description.getValue(),
                                                  tenu.getValue(),
                                                  entriesDataView.getItems().toList()));
            onSuccess.run();
            close();
        }));
    }

}

package ch.mvurdorf.platform.noten;

import ch.mvurdorf.platform.common.Instrument;
import ch.mvurdorf.platform.common.Notenschluessel;
import ch.mvurdorf.platform.common.Stimme;
import ch.mvurdorf.platform.common.Stimmlage;
import ch.mvurdorf.platform.ui.LocalizedEnumRenderer;
import ch.mvurdorf.platform.ui.i18n.UploadGermanI18N;
import com.vaadin.componentfactory.pdfviewer.PdfViewer;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import com.vaadin.flow.server.streams.UploadHandler;
import com.vaadin.flow.theme.lumo.LumoUtility.Gap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.pdfbox.Loader;
import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import static ch.mvurdorf.platform.ui.ComponentUtil.primaryButton;
import static com.vaadin.flow.component.ModalityMode.STRICT;
import static com.vaadin.flow.component.ScrollIntoViewOption.Behavior.SMOOTH;
import static com.vaadin.flow.component.Unit.PIXELS;
import static com.vaadin.flow.component.button.ButtonVariant.LUMO_ICON;
import static com.vaadin.flow.component.button.ButtonVariant.LUMO_TERTIARY;
import static com.vaadin.flow.component.icon.VaadinIcon.CHEVRON_CIRCLE_RIGHT;
import static com.vaadin.flow.component.icon.VaadinIcon.PLUS;
import static com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.END;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Objects.requireNonNull;
import static lombok.AccessLevel.PRIVATE;
import static org.apache.commons.lang3.math.NumberUtils.toInt;

@Slf4j
@RequiredArgsConstructor(access = PRIVATE)
public class NotenPdfUploadDialog extends Dialog {

    private final NotenPdfUploadService notenPdfUploadService;
    private final Consumer<Boolean> uploadedCallback;

    private boolean pdfUploaded = false;
    private int pageCount = 0;
    // the components are created in init(), called right after construction
    @SuppressWarnings("NullAway.Init")
    private PdfViewer pdfViewer;
    @SuppressWarnings("NullAway.Init")
    private Scroller scroller;
    @SuppressWarnings("NullAway.Init")
    private NotenPdfAssignmentContainer notenPdfAssignmentContainer;
    @SuppressWarnings("NullAway.Init")
    private Button save;
    @SuppressWarnings("NullAway.Init")
    private Upload csvUpload;
    private byte @Nullable [] uploadedFile;

    public static void show(NotenPdfUploadService notenPdfUploadService, KompositionDto komposition,
                            Consumer<Boolean> uploadedCallback) {
        var dialog = new NotenPdfUploadDialog(notenPdfUploadService, uploadedCallback);
        dialog.init(komposition);
        dialog.setModality(STRICT);
        dialog.setCloseOnEsc(false);
        dialog.setCloseOnOutsideClick(false);
        dialog.setSizeFull();
        dialog.open();
    }

    private void init(KompositionDto komposition) {
        setHeaderTitle(komposition.titel());

        var upload = new Upload(UploadHandler.inMemory((metadata, data) -> {
            pdfUploaded = true;
            uploadedFile = data;
            save.setEnabled(true);
            csvUpload.setVisible(true);
            scroller.setVisible(true);
            pdfViewer.setSrc(DownloadHandler.fromInputStream(_ -> new DownloadResponse(new ByteArrayInputStream(data),
                                                                                       metadata.fileName(), metadata.contentType(), metadata.contentLength())));
            pdfViewer.setCustomTitle(metadata.fileName());
            pageCount = getPdfPageCount();
            notenPdfAssignmentContainer.add("%d-%d".formatted(1, pageCount));
        }));
        upload.setI18n(new UploadGermanI18N());
        upload.setAcceptedFileExtensions(".pdf");
        upload.setMaxFiles(1);
        upload.setMaxFileSize(1024 * 1024 * 100);
        upload.addFileRemovedListener(_ -> {
            pdfUploaded = false;
            save.setEnabled(false);
            csvUpload.setVisible(false);
            csvUpload.clearFileList();
            scroller.setVisible(false);
            pdfViewer.setSrc("");
            pdfViewer.setCustomTitle(null);
            notenPdfAssignmentContainer.reset();
        });
        upload.setWidthFull();

        csvUpload = new Upload(UploadHandler.inMemory((_, data) -> importFromCsv(data)));
        csvUpload.setI18n(new UploadGermanI18N());
        csvUpload.setAcceptedFileExtensions(".csv");
        csvUpload.setMaxFiles(1);
        csvUpload.setVisible(false);
        csvUpload.setWidthFull();
        csvUpload.setDropLabel(new Span("per CSV ausfüllen"));

        notenPdfAssignmentContainer = new NotenPdfAssignmentContainer(currentPage -> pdfViewer.setPage(currentPage));
        scroller = new Scroller(notenPdfAssignmentContainer);
        scroller.setSizeFull();
        scroller.setVisible(false);

        var uploadsContainer = new HorizontalLayout(upload, csvUpload);
        uploadsContainer.setWidthFull();
        var content = new VerticalLayout(uploadsContainer, scroller);
        content.setPadding(false);

        pdfViewer = new PdfViewer();
        pdfViewer.setSizeFull();
        pdfViewer.setAddDownloadButton(false);

        var splitLayout = new SplitLayout(content, pdfViewer);
        splitLayout.setSizeFull();
        add(splitLayout);

        getFooter().add(new Button("Verwerfen", _ -> close(false)));
        save = primaryButton("Speichern", () -> {
            if (!pdfUploaded) {
                Notification.show("Zuerst ein PDF hochladen!");
                save.setEnabled(true);
                return;
            }

            var assignments = notenPdfAssignmentContainer.get();
            if (assignments.isEmpty()) {
                Notification.show("Keine Notenzuweisungen vorhanden!");
                save.setEnabled(true);
            } else {
                try {
                    notenPdfUploadService.upload(requireNonNull(komposition.id()),
                                                 assignments,
                                                 requireNonNull(uploadedFile));
                    Notification.show("Noten erfolgreich hochgeladen!");
                    close(true);
                } catch (Exception e) {
                    save.setEnabled(true);
                    Notification.show("Fehler: " + e.getMessage());
                }
            }
        });
        save.setDisableOnClick(true);
        save.setEnabled(false);
        getFooter().add(save);
    }

    private void importFromCsv(byte[] data) {
        try {
            try (var reader = new BufferedReader(new InputStreamReader(new ByteArrayInputStream(data), UTF_8))) {
                var lines = reader.lines()
                                  .filter(line -> !line.isBlank())
                                  .toList();

                if (lines.size() < 2) {
                    Notification.show("CSV-Datei enthält keine Datenzeilen.");
                    csvUpload.clearFileList();
                    return;
                }

                record CsvRow(Set<Instrument> instruments, Set<Stimme> stimmen, String pages,
                              @Nullable Stimmlage stimmlage, @Nullable Notenschluessel notenschluessel) {}

                var errors = new ArrayList<String>();
                var rows = new ArrayList<CsvRow>();

                for (int i = 1; i < lines.size(); i++) {
                    var parts = lines.get(i).split(";", -1);
                    if (parts.length < 3) {
                        errors.add("Zeile " + i + ": Zu wenige Spalten");
                        continue;
                    }

                    var rowValid = true;

                    var instruments = new LinkedHashSet<Instrument>();
                    for (var part : parts[0].split("&")) {
                        var trimmed = part.trim();
                        var parsed = Instrument.parse(trimmed);
                        if (parsed.isPresent()) {
                            instruments.add(parsed.get());
                        } else {
                            errors.add("Zeile " + i + ": Unbekanntes Instrument: \"" + trimmed + "\"");
                            rowValid = false;
                        }
                    }

                    var stimmen = new LinkedHashSet<Stimme>();
                    if (!parts[1].isBlank()) {
                        for (var part : parts[1].split("&")) {
                            var trimmed = part.trim();
                            if (!trimmed.isBlank()) {
                                var parsed = Stimme.parse(trimmed);
                                if (parsed.isPresent()) {
                                    stimmen.add(parsed.get());
                                } else {
                                    errors.add("Zeile " + i + ": Unbekannte Stimme: \"" + trimmed + "\"");
                                    rowValid = false;
                                }
                            }
                        }
                    }

                    var pages = parts[2].trim();

                    Stimmlage stimmlage = null;
                    if (parts.length > 3 && !parts[3].isBlank()) {
                        var parsed = Stimmlage.parse(parts[3].trim());
                        if (parsed.isPresent()) {
                            stimmlage = parsed.get();
                        } else {
                            errors.add("Zeile " + i + ": Unbekannte Stimmlage: \"" + parts[3].trim() + "\"");
                            rowValid = false;
                        }
                    }

                    Notenschluessel notenschluessel = null;
                    if (parts.length > 4 && !parts[4].isBlank()) {
                        var parsed = Notenschluessel.parse(parts[4].trim());
                        if (parsed.isPresent()) {
                            notenschluessel = parsed.get();
                        } else {
                            errors.add("Zeile " + i + ": Unbekannter Notenschlüssel: \"" + parts[4].trim() + "\"");
                            rowValid = false;
                        }
                    }

                    if (rowValid) {
                        rows.add(new CsvRow(instruments, stimmen, pages, stimmlage, notenschluessel));
                    }
                }

                if (!errors.isEmpty()) {
                    Notification.show("CSV-Importfehler:\n" + String.join("\n", errors), 5000, Notification.Position.MIDDLE);
                    csvUpload.clearFileList();
                    return;
                }

                notenPdfAssignmentContainer.reset();
                for (var row : rows) {
                    notenPdfAssignmentContainer.addFromCsv(row.instruments(), row.stimmen(), row.pages(), row.stimmlage(), row.notenschluessel());
                }
                csvUpload.clearFileList();
            }
        } catch (Exception e) {
            log.error("CSV import failed", e);
            Notification.show("Fehler beim CSV-Import: " + e.getMessage());
            csvUpload.clearFileList();
        }
    }

    private int getPdfPageCount() {
        try (var pdDocument = Loader.loadPDF(requireNonNull(uploadedFile))) {
            return pdDocument.getNumberOfPages();
        } catch (IOException _) {
            return 0;
        }
    }

    public void close(boolean uploaded) {
        close();
        uploadedCallback.accept(uploaded);
    }

    @Override
    public void close() {
        // make sure memory is released
        uploadedFile = null;
        super.close();
    }

    private static class NotenPdfAssignmentContainer extends Composite<VerticalLayout> {

        private final List<NotenPdfAssignment> assignments = new ArrayList<>();
        private final Consumer<Integer> jumpToPage;
        private final Button addButton;

        public NotenPdfAssignmentContainer(Consumer<Integer> jumpToPage) {
            this.jumpToPage = jumpToPage;
            getContent().setSizeFull();
            getContent().setMargin(false);
            getContent().setPadding(false);

            addButton = new Button(PLUS.create(), _ -> {
                var pages = assignments.getLast().getPages();
                var nextPages = pages.isValid() ? "%d-%d".formatted(pages.to + 1, pages.to + 1 + (pages.to - pages.from)) : "";
                var notenPdfAssignment = new NotenPdfAssignment(nextPages, jumpToPage);
                assignments.add(notenPdfAssignment);
                getContent().addComponentAtIndex(assignments.size() - 1, notenPdfAssignment);
                notenPdfAssignment.scrollIntoView(SMOOTH);
            });
            getContent().add(addButton);
        }

        public List<CreateNotenPdfDto> get() {
            return assignments.stream()
                              .flatMap(assignment -> assignment.get().stream())
                              .toList();
        }

        public void add(String pages) {
            var notenPdfAssignment = new NotenPdfAssignment(pages, jumpToPage);
            assignments.add(notenPdfAssignment);
            getContent().addComponentAtIndex(assignments.size() - 1, notenPdfAssignment);
        }

        public void addFromCsv(Set<Instrument> instruments, Set<Stimme> stimmen, String pages,
                               @Nullable Stimmlage stimmlage, @Nullable Notenschluessel notenschluessel) {
            var notenPdfAssignment = new NotenPdfAssignment(pages, instruments, stimmen, stimmlage, notenschluessel, jumpToPage);
            assignments.add(notenPdfAssignment);
            getContent().addComponentAtIndex(assignments.size() - 1, notenPdfAssignment);
        }

        public void reset() {
            getContent().removeAll();
            assignments.clear();
            getContent().add(addButton);
        }
    }

    private static class NotenPdfAssignment extends Composite<HorizontalLayout> {

        private final Select<Notenschluessel> notenschluessel;
        private final Select<Stimmlage> stimmlage;
        private final MultiSelectComboBox<Instrument> instrumente;
        private final MultiSelectComboBox<Stimme> stimmen;
        private final TextField pages;

        public NotenPdfAssignment(String pagesValue, Consumer<Integer> jumpToPage) {
            this(pagesValue, Set.of(), Set.of(), null, null, jumpToPage);
        }

        public NotenPdfAssignment(String pagesValue,
                                  Set<Instrument> instrumenteValue,
                                  Set<Stimme> stimmenValue,
                                  @Nullable Stimmlage stimmlageValue,
                                  @Nullable Notenschluessel notenschluesselValue,
                                  Consumer<Integer> jumpToPage) {
            notenschluessel = new Select<>();
            notenschluessel.setEmptySelectionAllowed(true);
            notenschluessel.setLabel("Notenschlüssel");
            notenschluessel.setItems(Notenschluessel.values());
            notenschluessel.setRenderer(new LocalizedEnumRenderer<>(s -> s));
            notenschluessel.setWidth(150, PIXELS);
            notenschluessel.setValue(notenschluesselValue);

            stimmlage = new Select<>();
            stimmlage.setEmptySelectionAllowed(true);
            stimmlage.setLabel("Stimmlage");
            stimmlage.setItems(Stimmlage.values());
            stimmlage.setRenderer(new LocalizedEnumRenderer<>(s -> s));
            stimmlage.setWidth(100, PIXELS);
            stimmlage.setValue(stimmlageValue);

            instrumente = new MultiSelectComboBox<>("Instrumente");
            instrumente.setItems(Instrument.values());
            instrumente.setItemLabelGenerator(Instrument::getDescription);
            instrumente.setRequired(true);
            instrumente.setWidth(240, PIXELS);
            instrumente.setValue(instrumenteValue);

            stimmen = new MultiSelectComboBox<>("Stimmen");
            stimmen.setItems(Stimme.values());
            stimmen.setItemLabelGenerator(Stimme::getDescription);
            stimmen.setWidth(140, PIXELS);
            stimmen.setValue(stimmenValue);

            pages = new TextField("Seiten");
            pages.setValue(pagesValue);
            pages.setPlaceholder("z.B. 1-5 oder 9");
            pages.setRequired(true);
            pages.setWidth(100, PIXELS);

            var jumpButton = new Button(CHEVRON_CIRCLE_RIGHT.create(), _ -> {
                var p = parsePages(pages.getValue());
                if (p.isValid()) {
                    jumpToPage.accept(p.from());
                }
            });
            jumpButton.setTooltipText("Zur Seite springen");
            jumpButton.addThemeVariants(LUMO_TERTIARY, LUMO_ICON);

            getContent().setWidthFull();
            getContent().setMargin(false);
            getContent().setPadding(false);
            getContent().setWrap(true);
            getContent().addClassNames(Gap.Row.XSMALL, Gap.Column.MEDIUM);
            getContent().add(notenschluessel, stimmlage, instrumente, stimmen, pages, jumpButton);
            getContent().setAlignSelf(END, jumpButton);
        }

        public Optional<CreateNotenPdfDto> get() {
            if (instrumente.isEmpty() || pages.isEmpty()) {
                return Optional.empty();
            }

            var pagesFromTo = parsePages(pages.getValue());
            if (!pagesFromTo.isValid()) {
                return Optional.empty();
            }

            List<CreateNotenPdfAssignmentDto> assignments;
            if (stimmen.isEmpty()) {
                assignments = instrumente.getValue().stream()
                                         .map(instrument -> new CreateNotenPdfAssignmentDto(instrument, null))
                                         .toList();
            } else {
                // make cross-product
                assignments = instrumente.getValue().stream()
                                         .flatMap(instrument -> stimmen.getValue().stream()
                                                                       .map(stimme -> new CreateNotenPdfAssignmentDto(instrument, stimme)))
                                         .toList();
            }

            var dto = new CreateNotenPdfDto(stimmlage.getOptionalValue().orElse(null),
                                            notenschluessel.getOptionalValue().orElse(null),
                                            assignments,
                                            pagesFromTo.from(), pagesFromTo.to());

            return Optional.of(dto);
        }

        public Pages getPages() {
            return parsePages(pages.getValue());
        }

    }

    protected static Pages parsePages(String pages) {
        if (StringUtils.isBlank(pages)) {
            return Pages.invalid();
        }

        var split = StringUtils.split(pages, '-');
        if (split.length == 2) {
            return new Pages(toInt(split[0]), toInt(split[1]));
        } else if (split.length == 1) {
            return new Pages(toInt(split[0]), toInt(split[0]));
        } else {
            return Pages.invalid();
        }
    }

    protected record Pages(int from, int to) {

        public static Pages invalid() {
            return new Pages(0, 0);
        }

        public boolean isValid() {
            if (from == 0 || to == 0) {
                return false;
            }
            return from <= to;
        }
    }

}

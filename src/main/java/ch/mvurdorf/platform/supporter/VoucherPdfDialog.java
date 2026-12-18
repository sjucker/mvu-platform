package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.utils.DateUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;

import static ch.mvurdorf.platform.supporter.SupporterType.PASSIVMITGLIED;
import static ch.mvurdorf.platform.ui.ComponentUtil.primaryButton;
import static ch.mvurdorf.platform.ui.ComponentUtil.secondaryButton;
import static com.vaadin.flow.component.ModalityMode.STRICT;

/**
 * Exports the vouchers of supporters as printable PDF.
 */
@Slf4j
public class VoucherPdfDialog extends Dialog {

    private final SupporterVoucherPdfService service;

    private VoucherPdfDialog(SupporterVoucherPdfService service) {
        this.service = service;
    }

    public static void show(SupporterVoucherPdfService service) {
        var dialog = new VoucherPdfDialog(service);
        dialog.init();
        dialog.setModality(STRICT);
        dialog.setResizable(true);
        dialog.setCloseOnOutsideClick(false);
        dialog.setMinWidth("50%");
        dialog.open();
    }

    private void init() {
        setHeaderTitle("Gutscheine drucken");
        var formLayout = new FormLayout();

        var type = new Select<SupporterType>();
        type.setLabel("Typ");
        type.setItems(SupporterType.values());
        type.setItemLabelGenerator(SupporterType::getDescription);
        type.setValue(PASSIVMITGLIED);
        type.setEmptySelectionAllowed(false);

        var prefix = new ComboBox<VoucherPrefixDto>("Code-Prefix");
        prefix.setItemLabelGenerator(VoucherPrefixDto::label);
        prefix.setRequiredIndicatorVisible(true);
        prefix.setItems(service.prefixes(type.getValue()));
        type.addValueChangeListener(event -> {
            prefix.clear();
            prefix.setItems(service.prefixes(event.getValue()));
        });

        formLayout.add(type, prefix);

        var paidWithinMonths = new IntegerField("Nur bei Bezahlung in den letzten Monaten");
        paidWithinMonths.setMin(1);
        paidWithinMonths.setClearButtonVisible(true);
        paidWithinMonths.setPlaceholder("Alle");
        paidWithinMonths.setHelperText("Optional, z.B. 12 = nur wer in den letzten 12 Monaten bezahlt hat");
        formLayout.add(paidWithinMonths);

        var postOnly = new Checkbox("Nur Post-Empfänger", true);
        formLayout.add(postOnly);

        getFooter().add(secondaryButton("Abbrechen", this::close));
        getFooter().add(primaryButton("PDF erstellen", () -> {
            if (prefix.isEmpty()) {
                prefix.setInvalid(true);
                prefix.setErrorMessage("Code-Prefix auswählen");
                return;
            }
            if (paidWithinMonths.isInvalid()) {
                return;
            }
            export(prefix.getValue().prefix(), type.getValue(), paidWithinMonths.getValue(), postOnly.getValue());
        }));

        add(formLayout);
    }

    private void export(String prefix, SupporterType type, Integer paidWithinMonths, boolean postOnly) {
        try {
            service.export(prefix, type, paidWithinMonths, postOnly)
                   .ifPresentOrElse(bytes -> {
                       var fileName = "gutscheine-%s-%s.pdf".formatted(prefix, DateUtil.today());
                       var registration = VaadinSession.getCurrent()
                                                       .getResourceRegistry()
                                                       .registerResource(DownloadHandler.fromInputStream(_ -> new DownloadResponse(new ByteArrayInputStream(bytes),
                                                                                                                                   fileName,
                                                                                                                                   "application/pdf",
                                                                                                                                   bytes.length)));
                       UI.getCurrent().getPage().open(registration.getResourceUri().toString());
                       close();
                   }, () -> Notification.show("Keine Gutscheine gefunden"));
        } catch (Exception e) {
            log.error("could not export vouchers", e);
            Notification.show("Export fehlgeschlagen...");
        }
    }
}

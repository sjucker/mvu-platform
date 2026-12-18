package ch.mvurdorf.platform.supporter;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import org.apache.commons.lang3.function.BooleanConsumer;

import static ch.mvurdorf.platform.supporter.SupporterType.PASSIVMITGLIED;
import static ch.mvurdorf.platform.ui.ComponentUtil.datePicker;
import static ch.mvurdorf.platform.ui.ComponentUtil.primaryButton;
import static com.vaadin.flow.component.ModalityMode.STRICT;

public class VouchersDialog extends Dialog {

    private final SupporterService service;

    private VouchersDialog(SupporterService service) {
        this.service = service;
    }

    public static void show(SupporterService service, BooleanConsumer callback) {
        var dialog = create(service, callback);
        dialog.setModality(STRICT);
        dialog.setResizable(true);
        dialog.setCloseOnOutsideClick(false);
        dialog.setMinWidth("66%");
        dialog.open();
    }

    static VouchersDialog create(SupporterService service, BooleanConsumer callback) {
        var dialog = new VouchersDialog(service);
        dialog.init(callback);
        return dialog;
    }

    private void init(BooleanConsumer callback) {
        setHeaderTitle("Gutscheine erstellen");
        var formLayout = new FormLayout();
        var type = new Select<SupporterType>();
        type.setItems(SupporterType.values());
        type.setItemLabelGenerator(SupporterType::getDescription);
        type.setValue(PASSIVMITGLIED);
        formLayout.add(type);

        var prefix = new TextField("Code-Prefix");
        prefix.setRequiredIndicatorVisible(true);
        prefix.setManualValidation(true);
        prefix.addValueChangeListener(_ -> validatePrefix(prefix, type.getValue()));
        type.addValueChangeListener(_ -> {
            if (!prefix.isEmpty()) {
                validatePrefix(prefix, type.getValue());
            }
        });
        formLayout.add(prefix);
        var description = new TextField("Beschreibung");
        formLayout.add(description);
        var validUntil = datePicker("Gültig bis");
        formLayout.add(validUntil);
        var paidWithinMonths = new IntegerField("Nur bei Bezahlung in den letzten Monaten");
        paidWithinMonths.setMin(1);
        paidWithinMonths.setClearButtonVisible(true);
        paidWithinMonths.setPlaceholder("Alle");
        paidWithinMonths.setHelperText("Optional, z.B. 12 = nur sichtbar, wer in den letzten 12 Monaten bezahlt hat");
        formLayout.add(paidWithinMonths);

        getFooter().add(new Button("Abbrechen", _ -> close()));
        getFooter().add(primaryButton("Speichern", () -> {
            if (!validatePrefix(prefix, type.getValue()) || paidWithinMonths.isInvalid()) {
                return;
            }
            service.createVouchers(prefix.getValue().strip(), description.getValue(), validUntil.getValue(), type.getValue(),
                                   paidWithinMonths.getValue());
            callback.accept(true);
            close();
        }));

        add(formLayout);
    }

    private boolean validatePrefix(TextField prefix, SupporterType type) {
        var value = prefix.getValue().strip();
        if (value.isEmpty()) {
            prefix.setErrorMessage("Code-Prefix eingeben");
            prefix.setInvalid(true);
        } else if (service.voucherPrefixExists(value, type)) {
            prefix.setErrorMessage("Code-Prefix wird für %s bereits verwendet".formatted(type.getDescription()));
            prefix.setInvalid(true);
        } else {
            prefix.setInvalid(false);
        }
        return !prefix.isInvalid();
    }
}

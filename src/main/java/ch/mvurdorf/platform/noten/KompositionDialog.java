package ch.mvurdorf.platform.noten;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static ch.mvurdorf.platform.noten.NotenFormat.KONZERTMAPPE;
import static ch.mvurdorf.platform.ui.ComponentUtil.primaryButton;
import static com.vaadin.flow.component.ModalityMode.STRICT;
import static com.vaadin.flow.component.Unit.PERCENTAGE;
import static com.vaadin.flow.component.textfield.Autocomplete.OFF;
import static java.util.Optional.ofNullable;

public class KompositionDialog extends Dialog {

    private final Consumer<KompositionDto> callback;

    private KompositionDialog(Consumer<KompositionDto> callback) {
        this.callback = callback;
    }

    public static void show(@Nullable KompositionDto existingKomposition, Consumer<KompositionDto> callback) {
        var dialog = new KompositionDialog(callback);
        dialog.init(existingKomposition);
        dialog.setModality(STRICT);
        dialog.setCloseOnOutsideClick(false);
        dialog.setMinWidth(66, PERCENTAGE);
        dialog.open();
    }

    public static void show(Consumer<KompositionDto> callback) {
        show(null, callback);
    }

    private void init(@Nullable KompositionDto existingKomposition) {
        var formLayout = new FormLayout();
        var titel = new TextField("Titel");
        titel.setRequired(true);
        titel.setAutocomplete(OFF);
        formLayout.add(titel, 2);

        var komponist = new TextField("Komponist");
        komponist.setAutocomplete(OFF);
        formLayout.add(komponist);

        var arrangeur = new TextField("Arrangeur");
        arrangeur.setAutocomplete(OFF);
        formLayout.add(arrangeur);

        var format = new Select<NotenFormat>();
        format.setLabel("Format");
        format.setItems(NotenFormat.values());
        format.setValue(KONZERTMAPPE);
        format.setItemLabelGenerator(NotenFormat::getDescription);
        formLayout.add(format);

        var audioSample = new TextField("Hörprobe (URL)");
        audioSample.setAutocomplete(OFF);
        formLayout.add(audioSample);

        var comment = new TextArea("Kommentar");
        formLayout.add(comment, 2);

        if (existingKomposition != null) {
            titel.setValue(existingKomposition.titel());
            ofNullable(existingKomposition.komponist()).ifPresent(komponist::setValue);
            ofNullable(existingKomposition.arrangeur()).ifPresent(arrangeur::setValue);
            format.setValue(existingKomposition.format());
            ofNullable(existingKomposition.audioSample()).ifPresent(audioSample::setValue);
            ofNullable(existingKomposition.comment()).ifPresent(comment::setValue);
        }

        add(formLayout);

        getFooter().add(new Button("Abbrechen", _ -> close()),
                        primaryButton("Speichern", () -> {
                            callback.accept(new KompositionDto(existingKomposition != null ? existingKomposition.id() : null,
                                                               titel.getValue(),
                                                               komponist.getOptionalValue().orElse(null),
                                                               arrangeur.getOptionalValue().orElse(null),
                                                               format.getValue(),
                                                               audioSample.getOptionalValue().orElse(null),
                                                               comment.getOptionalValue().orElse(null),
                                                               0));
                            close();
                        }));
    }
}

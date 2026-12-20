package ch.mvurdorf.platform.ui;

import ch.mvurdorf.platform.ui.StyleUtility.IconStyle;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.function.ValueProvider;
import com.vaadin.flow.server.StreamRegistration;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import com.vaadin.flow.theme.lumo.LumoUtility.IconSize;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static ch.mvurdorf.platform.utils.FormatUtil.LOCALE;
import static com.vaadin.flow.component.button.ButtonVariant.LUMO_PRIMARY;
import static com.vaadin.flow.component.button.ButtonVariant.LUMO_TERTIARY;
import static com.vaadin.flow.theme.lumo.LumoUtility.TextColor.PRIMARY;

public final class ComponentUtil {

    private ComponentUtil() {
    }

    public static Icon clickableIcon(VaadinIcon vaadinIcon, Runnable action) {
        var icon = new Icon(vaadinIcon);
        icon.addClassNames(PRIMARY, IconSize.SMALL, IconStyle.CLICKABLE);
        icon.addClickListener(_ -> action.run());
        return icon;
    }

    public static Button primaryButton(String label, Runnable action) {
        var button = new Button(label, _ -> action.run());
        button.addThemeVariants(LUMO_PRIMARY);
        return button;
    }

    public static Button secondaryButton(String label, Runnable action) {
        return new Button(label, _ -> action.run());
    }

    public static Button tertiaryButton(String label, Runnable action) {
        var button = new Button(label, _ -> action.run());
        button.addThemeVariants(LUMO_TERTIARY);
        return button;
    }

    public static DatePicker datePicker() {
        return datePicker("");
    }

    public static DatePicker datePicker(String label) {
        var germanI18n = new DatePicker.DatePickerI18n();
        germanI18n.setMonthNames(List.of("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"));
        germanI18n.setWeekdays(List.of("Sonntag", "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag"));
        germanI18n.setWeekdaysShort(List.of("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa"));
        germanI18n.setToday("Heute");
        germanI18n.setCancel("Abbrechen");
        germanI18n.setFirstDayOfWeek(1); // Monday

        var datePicker = new DatePicker(label);
        datePicker.setLocale(LOCALE);
        datePicker.setI18n(germanI18n);
        return datePicker;
    }

    public static TimePicker timePicker() {
        return timePicker("");
    }

    public static TimePicker timePicker(String label) {
        var timePicker = new TimePicker(label);
        timePicker.setLocale(LOCALE);
        return timePicker;
    }

    /**
     * Opens the given content as a download in a new browser tab. The download is registered with the session only
     * until it was served once, so the (possibly large) content does not stay in memory for the rest of the session.
     *
     * @param contentType content type, or null to derive it from the file name
     */
    public static void openDownload(byte[] content, String fileName, String contentType) {
        var registration = new AtomicReference<StreamRegistration>();
        var delegate = DownloadHandler.fromInputStream(_ -> new DownloadResponse(new ByteArrayInputStream(content),
                                                                                 fileName, contentType, content.length));
        DownloadHandler oneShot = event -> {
            try {
                delegate.handleDownloadRequest(event);
            } finally {
                // the download request does not hold the session lock, so unregister via access()
                event.getSession().access(() -> registration.get().unregister());
            }
        };
        registration.set(VaadinSession.getCurrent().getResourceRegistry().registerResource(oneShot));
        UI.getCurrent().getPage().open(registration.get().getResourceUri().toString());
    }

    public static <T> ValueProvider<T, Image> image(Function<T, String> name, Function<T, byte[]> bytes) {
        return t -> new Image(DownloadHandler.fromInputStream(_ -> new DownloadResponse(new ByteArrayInputStream(bytes.apply(t)),
                                                                                        name.apply(t), null, -1)), "");
    }
}

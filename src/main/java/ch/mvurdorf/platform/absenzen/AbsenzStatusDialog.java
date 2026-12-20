package ch.mvurdorf.platform.absenzen;

import ch.mvurdorf.platform.common.AbsenzState;
import ch.mvurdorf.platform.common.Register;
import ch.mvurdorf.platform.security.AuthenticatedUser;
import ch.mvurdorf.platform.ui.ComponentUtil;
import ch.mvurdorf.platform.ui.LocalizedEnumRenderer;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.function.ValueProvider;

import java.util.List;
import java.util.Map;

import static ch.mvurdorf.platform.common.AbsenzState.NEGATIVE;
import static ch.mvurdorf.platform.common.AbsenzState.POSITIVE;
import static ch.mvurdorf.platform.security.LoginService.ABSENZEN_GROUP;
import static com.vaadin.flow.component.ModalityMode.STRICT;
import static com.vaadin.flow.component.Unit.PERCENTAGE;
import static com.vaadin.flow.component.Unit.PIXELS;
import static com.vaadin.flow.component.grid.ColumnTextAlign.CENTER;
import static com.vaadin.flow.component.grid.Grid.SelectionMode.NONE;
import static com.vaadin.flow.component.icon.VaadinIcon.THUMBS_DOWN;
import static com.vaadin.flow.component.icon.VaadinIcon.THUMBS_UP;

public class AbsenzStatusDialog extends Dialog {

    private final AbsenzenService absenzenService;
    private final AuthenticatedUser authenticatedUser;

    @SuppressWarnings("NullAway.Init") // initialized in init(), called right after construction
    private Grid<Row> grid;

    private AbsenzStatusDialog(AbsenzenService absenzenService, AuthenticatedUser authenticatedUser) {
        this.absenzenService = absenzenService;
        this.authenticatedUser = authenticatedUser;
    }

    public static void show(AbsenzenService absenzenService, AuthenticatedUser authenticatedUser, EventAbsenzSummaryDto event, Runnable callback) {
        var dialog = new AbsenzStatusDialog(absenzenService, authenticatedUser);
        dialog.init(event.id(), callback);
        dialog.setModality(STRICT);
        dialog.setCloseOnOutsideClick(false);
        dialog.setHeaderTitle(event.getTitleWithDate());
        dialog.setMaxWidth(100, PERCENTAGE);
        dialog.setWidth(1000, PIXELS);
        dialog.open();
    }

    private void init(Long eventId, Runnable callback) {
        grid = new Grid<>();
        grid.setSelectionMode(NONE);
        grid.addColumn(row -> row instanceof RegisterHeader(var register) ? register.getDescription() : "").setWidth("120px").setFlexGrow(0).setHeader("Register");
        if (authenticatedUser.hasWritePermission(ABSENZEN_GROUP)) {
            grid.addComponentColumn(absenzStatusUpdater(NEGATIVE, THUMBS_DOWN, eventId)).setWidth("70px").setFlexGrow(0).setTextAlign(CENTER);
            grid.addComponentColumn(absenzStatusUpdater(POSITIVE, THUMBS_UP, eventId)).setWidth("70px").setFlexGrow(0).setTextAlign(CENTER);
        }
        grid.addColumn(row -> row instanceof Member(var dto) ? dto.name() : "").setWidth("180px").setFlexGrow(0).setHeader("Name");
        grid.addColumn(row -> row instanceof Member(var dto) ? dto.remark() : "").setWidth("150px").setResizable(true).setHeader("Bemerkung");
        grid.addColumn(new LocalizedEnumRenderer<>(row -> row instanceof Member(var dto) ? dto.status() : null)).setWidth("120px").setFlexGrow(0).setHeader("Status");
        grid.setPartNameGenerator(row -> row instanceof Member(var dto) ? "absenz-status-" + dto.status() : null);
        grid.setItems(getItems(eventId));

        add(grid);

        getFooter().add(ComponentUtil.secondaryButton("Schliessen", () -> {
            close();
            callback.run();
        }));
    }

    private ValueProvider<Row, ? extends Component> absenzStatusUpdater(AbsenzState state, VaadinIcon icon, Long eventId) {
        return row -> {
            if (row instanceof Member(var dto) && dto.status() != state) {
                var result = ComponentUtil.clickableIcon(icon, () -> {
                    absenzenService.upsert(eventId, dto.loginId(), state);
                    grid.setItems(getItems(eventId));
                });
                result.setColor("grey");
                return result;
            }
            return new Div();
        };
    }

    private List<Row> getItems(Long eventId) {
        var absenzenPerRegister = absenzenService.findAbsenzenStatusByEvent(eventId);
        return absenzenPerRegister.entrySet().stream()
                                  .sorted(Map.Entry.comparingByKey())
                                  .<Row>mapMulti((entry, consumer) -> {
                                      consumer.accept(new RegisterHeader(entry.getKey()));
                                      entry.getValue().forEach(dto -> consumer.accept(new Member(dto)));
                                  })
                                  .toList();
    }

    /**
     * A grid row: either a header row grouping the members of a register, or a member's absence status.
     */
    private sealed interface Row permits RegisterHeader, Member {
    }

    private record RegisterHeader(Register register) implements Row {
    }

    private record Member(AbsenzStatusDto dto) implements Row {
    }
}

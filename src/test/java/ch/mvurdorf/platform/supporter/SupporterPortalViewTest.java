package ch.mvurdorf.platform.supporter;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.tabs.TabSheet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static ch.mvurdorf.platform.supporter.SupporterType.GOENNER;
import static org.assertj.core.api.Assertions.assertThat;

@ViewPackages(classes = SupporterPortalView.class)
class SupporterPortalViewTest extends BrowserlessTest {

    private static final SupporterVoucherDto OPEN = new SupporterVoucherDto("jako27-abc", "Jahreskonzert", LocalDate.of(2099, 12, 31),
                                                                            null, null, null, "jako27", SupporterType.GOENNER);
    private static final SupporterVoucherDto REDEEMED = new SupporterVoucherDto("fest-xyz", "Sommerfest", LocalDate.of(2099, 6, 30),
                                                                                LocalDateTime.of(2026, 6, 1, 18, 0), "Kasse", null, "fest", SupporterType.GOENNER);
    private static final SupporterVoucherDto EXPIRED = new SupporterVoucherDto("alt-123", "Abgelaufen", LocalDate.of(2000, 1, 1),
                                                                               null, null, null, "alt", SupporterType.GOENNER);

    private SupporterDto supporter;

    private final SupporterService service = new SupporterService(null, null, null, null, null, null, null, null) {
        @Override
        public Optional<SupporterDto> findByUUID(String uuid) {
            return Optional.ofNullable(supporter).filter(it -> it.uuid().equals(uuid));
        }

        @Override
        public byte[] qrCode(Long externalId, SupporterVoucherDto voucher) {
            return new byte[]{1, 2, 3};
        }
    };

    @Test
    @DisplayName("shows the vouchers as cards")
    void setParameter_vouchersAsCards() {
        supporter = supporter(List.of(OPEN, REDEEMED, EXPIRED));
        open("uuid-1");

        find(TabSheet.class).single().setSelectedIndex(1);

        var cards = find(Card.class).all();
        assertThat(cards).as("expired voucher is not shown, newest first").hasSize(2);
        assertThat(texts(cards.getFirst())).containsExactly("Code: jako27-abc");
        assertThat(texts(cards.getLast())).containsExactly("Code: fest-xyz", "Eingelöst: 01.06.2026 18:00");
        assertThat(cards).allSatisfy(card -> assertThat(card.getChildren().filter(Image.class::isInstance)).hasSize(1));
    }

    @Test
    @DisplayName("shows a message when the supporter is not found")
    void setParameter_notFound() {
        supporter = supporter(List.of(OPEN));
        open("unknown");

        assertThat(find(Paragraph.class).single().getText()).isEqualTo("Supporter nicht gefunden.");
        assertThat(find(Card.class).all()).isEmpty();
    }

    private void open(String uuid) {
        var view = new SupporterPortalView(service);
        view.setParameter(null, uuid);
        UI.getCurrent().add(view);
    }

    private static List<String> texts(Card card) {
        return card.getChildren()
                   .filter(Div.class::isInstance)
                   .map(it -> ((Div) it).getText())
                   .toList();
    }

    private static SupporterDto supporter(List<SupporterVoucherDto> vouchers) {
        return new SupporterDto(1L, GOENNER, 1000L, "uuid-1", "Lieber", "Max", "Muster", "Weg", "1", "8902", "Urdorf", "CH",
                                null, null, null, null, true, false, LocalDateTime.of(2025, 1, 1, 0, 0), List.of(), vouchers);
    }
}

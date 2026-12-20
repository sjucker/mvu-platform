package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.config.PlatformProperties;
import ch.mvurdorf.platform.security.AuthenticatedUser;
import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.provider.DataProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@ViewPackages(classes = SupporterView.class)
class SupporterViewTest extends BrowserlessTest {

    private final SupporterService supporterService = new SupporterService(null, null, null, null, null, null, null, null) {
        @Override
        public ConfigurableFilterDataProvider<SupporterDto, Void, String> dataProvider() {
            return DataProvider.<SupporterDto, String>fromFilteringCallbacks(_ -> Stream.empty(), _ -> 0).withConfigurableFilter();
        }
    };

    private final SupporterVoucherPdfService voucherPdfService = new SupporterVoucherPdfService(null, null) {
        @Override
        public List<VoucherPrefixDto> prefixes(SupporterType type) {
            return List.of();
        }
    };

    private final PlatformProperties platformProperties = new PlatformProperties("https://example.com", "https://example.com", false, null);

    @Test
    @DisplayName("write user can print and scan vouchers")
    void supporterView_writeUser() {
        open(true);

        assertThat(buttons()).contains("Gutscheine drucken", "Gutschein scannen");

        test(find(Button.class).withText("Gutscheine drucken").single()).click();
        assertThat(find(Dialog.class).single().isOpened()).isTrue();
    }

    @Test
    @DisplayName("read user cannot scan vouchers")
    void supporterView_readUser() {
        open(false);

        assertThat(buttons()).contains("Gutscheine drucken").doesNotContain("Gutschein scannen");
    }

    private void open(boolean writePermission) {
        var authenticatedUser = new AuthenticatedUser(null, null, null) {
            @Override
            public boolean hasWritePermission(String group) {
                return writePermission;
            }

            @Override
            public boolean hasReadPermission(String group) {
                return !writePermission;
            }
        };
        UI.getCurrent().add(new SupporterView(supporterService, new SupporterExcelService(supporterService), voucherPdfService,
                                              authenticatedUser, platformProperties));
    }

    private List<String> buttons() {
        return find(Button.class).all().stream().map(Button::getText).toList();
    }
}

package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.ui.CardContainer;
import ch.mvurdorf.platform.utils.DateUtil;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.UnorderedList;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.validator.EmailValidator;
import com.vaadin.flow.data.validator.StringLengthValidator;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import com.vaadin.flow.theme.lumo.LumoUtility.MaxWidth;
import com.vaadin.flow.theme.lumo.LumoUtility.Padding;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;

import static ch.mvurdorf.platform.ui.ComponentUtil.datePicker;
import static ch.mvurdorf.platform.ui.ComponentUtil.image;
import static ch.mvurdorf.platform.ui.ComponentUtil.primaryButton;
import static ch.mvurdorf.platform.utils.FormatUtil.formatDate;
import static ch.mvurdorf.platform.utils.FormatUtil.formatDateTime;
import static org.apache.commons.lang3.StringUtils.isNotBlank;

@Slf4j
@PageTitle("Supporter")
@Route(value = "portal", autoLayout = false)
@AnonymousAllowed
public class SupporterPortalView extends AppLayout implements HasUrlParameter<String> {

    private final SupporterService supporterService;

    public SupporterPortalView(SupporterService supporterService) {
        this.supporterService = supporterService;

        var title = new H3("Supporter");
        title.addClassName(Padding.SMALL);
        addToNavbar(title);
    }

    @Override
    public void setParameter(BeforeEvent event, String parameter) {
        var supporter = supporterService.findByUUID(parameter).orElse(null);
        if (supporter != null) {
            log.info("supporter {} (Referenz-Nr. {}) accessed the portal", supporter.id(), supporter.externalId());
            var tabs = new TabSheet();
            tabs.setSizeFull();
            tabs.add(new Tab("Bezahlen"), createBezahlenTab(supporter));
            tabs.add(new Tab("Gutscheine"), createVouchersTab(supporter));
            tabs.add(new Tab("Daten"), createDatenTab(supporter));
            setContent(tabs);
        } else {
            setContent(new VerticalLayout(new Paragraph("Supporter nicht gefunden.")));
        }
    }

    private Component createBezahlenTab(SupporterDto supporter) {
        var content = new VerticalLayout();
        content.setSizeFull();

        content.add(new Anchor(DownloadHandler.fromInputStream(_ -> new DownloadResponse(new ByteArrayInputStream(supporterService.qrBillPdf(supporter.externalId()).orElseThrow()),
                                                                                         "qr-rechnung.pdf", null, -1)), "Rechnung als PDF herunterladen"));

        var qrBillImage = new Image(DownloadHandler.fromInputStream(_ -> new DownloadResponse(new ByteArrayInputStream(supporterService.qrBill(supporter.externalId()).orElseThrow()),
                                                                                              "qr-bill.png", null, -1)), "QR-Rechnung");
        qrBillImage.addClassName(MaxWidth.FULL);
        content.add(qrBillImage);

        if (!supporter.payments().isEmpty()) {
            content.add(new H3("Vergangene Bezahlungen"));
            content.add(new UnorderedList(supporter.paymentsNewestFirst().stream()
                                                   .map(it -> new ListItem(it.description()))
                                                   .toArray(ListItem[]::new)));

        }

        return content;
    }

    private Component createVouchersTab(SupporterDto supporter) {
        var content = new VerticalLayout();
        content.setSizeFull();

        // one card per voucher instead of a grid: a multi-column grid cuts off the QR code on narrow (mobile) screens
        var cards = new CardContainer();
        for (var voucher : supporter.accessibleVouchers(DateUtil.today())) {
            var card = new Card();
            card.setTitle(new Div(voucher.description()));
            card.setSubtitle(new Div("Gültig bis " + formatDate(voucher.validUntil())));
            card.add(new Div("Code: " + voucher.code()));
            if (voucher.redeemedAt() != null) {
                card.add(new Div("Eingelöst: " + formatDateTime(voucher.redeemedAt())));
            }
            var qrCode = image(SupporterVoucherDto::code, dto -> supporterService.qrCode(supporter.externalId(), dto)).apply(voucher);
            qrCode.setAlt("QR-Code");
            qrCode.setWidth("200px");
            qrCode.addClassName(MaxWidth.FULL);
            card.add(qrCode);
            cards.add(card);
        }

        content.add(cards);
        return content;
    }

    private Component createDatenTab(SupporterDto supporter) {
        var content = new VerticalLayout();
        content.setSizeFull();

        var binder = new Binder<>(SupporterEditDto.class);

        var formLayout = new FormLayout();
        formLayout.setMaxWidth("48em"); // keep the two columns close together on wide screens

        var anrede = new Select<String>();
        anrede.setItems("Liebe", "Lieber", "Hallo");
        binder.bind(anrede, SupporterEditDto::getAnrede, SupporterEditDto::setAnrede);
        formLayout.setColspan(formLayout.addFormItem(anrede, "Anrede"), 2);

        var vorname = new TextField();
        binder.forField(vorname)
              .withValidator(new StringLengthValidator("Vorname muss zwischen 1 und 255 Zeichen haben", 1, 255))
              .bind(SupporterEditDto::getVorname, SupporterEditDto::setVorname);
        formLayout.addFormItem(vorname, "Vorname");

        var nachname = new TextField();
        binder.forField(nachname)
              .withValidator(new StringLengthValidator("Nachname muss zwischen 1 und 255 Zeichen haben", 1, 255))
              .bind(SupporterEditDto::getNachname, SupporterEditDto::setNachname);
        formLayout.addFormItem(nachname, "Nachname");

        var strasse = new TextField();
        binder.forField(strasse)
              .withValidator(new StringLengthValidator("Strasse muss zwischen 1 und 255 Zeichen haben", 1, 255))
              .bind(SupporterEditDto::getStrasse, SupporterEditDto::setStrasse);
        formLayout.addFormItem(strasse, "Strasse");

        var strasseNr = new TextField();
        binder.forField(strasseNr)
              .withValidator(new StringLengthValidator("Nr. muss zwischen 1 und 5 Zeichen haben", 1, 5))
              .bind(SupporterEditDto::getStrasseNr, SupporterEditDto::setStrasseNr);
        formLayout.addFormItem(strasseNr, "Nr.");

        var plz = new TextField();
        binder.forField(plz)
              .withValidator(new StringLengthValidator("PLZ muss zwischen 1 und 10 Zeichen haben", 1, 10))
              .bind(SupporterEditDto::getPlz, SupporterEditDto::setPlz);
        formLayout.addFormItem(plz, "PLZ");

        var ort = new TextField();
        binder.forField(ort)
              .withValidator(new StringLengthValidator("Ort muss zwischen 1 und 255 Zeichen haben", 1, 255))
              .bind(SupporterEditDto::getOrt, SupporterEditDto::setOrt);
        formLayout.addFormItem(ort, "Ort");

        var email = new TextField();
        email.setWidthFull();
        binder.forField(email)
              .withNullRepresentation("")
              .withValidator(new EmailValidator("Valide E-Mail eingeben", true))
              .withValidator(new StringLengthValidator("E-Mail darf maximal 255 Zeichen haben", 0, 255))
              .bind(SupporterEditDto::getEmail, SupporterEditDto::setEmail);
        formLayout.setColspan(formLayout.addFormItem(email, "E-Mail"), 2);

        var birthday = datePicker();
        birthday.setMax(DateUtil.today());
        birthday.setClearButtonVisible(true);
        binder.bind(birthday, SupporterEditDto::getBirthday, SupporterEditDto::setBirthday);
        formLayout.setColspan(formLayout.addFormItem(birthday, "Geburtsdatum"), 2);

        var kommunikationPost = new Checkbox();
        binder.bind(kommunikationPost, SupporterEditDto::isKommunikationPost, SupporterEditDto::setKommunikationPost);
        formLayout.addFormItem(kommunikationPost, "Kommunikation per Post");

        var kommunikationEmail = new Checkbox();
        binder.forField(kommunikationEmail)
              .withValidator(checked -> !checked || isNotBlank(email.getValue()),
                             "Für Kommunikation per E-Mail muss eine E-Mail angegeben werden")
              .bind(SupporterEditDto::isKommunikationEmail, SupporterEditDto::setKommunikationEmail);
        formLayout.addFormItem(kommunikationEmail, "Kommunikation per E-Mail");

        var edit = supporter.edit();
        binder.readBean(edit);
        content.add(formLayout);
        var save = primaryButton("Speichern", () -> {
            var oldData = edit.toString();
            if (binder.writeBeanIfValid(edit)) {
                supporterService.update(edit);
                log.info("supporter {} (Referenz-Nr. {}) updated their data in the portal: old={}, new={}",
                         supporter.id(), supporter.externalId(), oldData, edit);
                Notification.show("Gespeichert!");
            } else {
                Notification.show("Bitte alle Felder ausfüllen");
            }
        });
        save.setDisableOnClick(true);
        save.setEnabled(false);
        binder.addValueChangeListener(_ -> save.setEnabled(true));
        content.add(save);

        return content;
    }

}

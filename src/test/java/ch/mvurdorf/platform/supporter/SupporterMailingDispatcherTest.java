package ch.mvurdorf.platform.supporter;

import ch.mvurdorf.platform.config.PlatformProperties;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterMailingAttachmentDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterMailingDao;
import ch.mvurdorf.platform.jooq.tables.daos.SupporterMailingRecipientDao;
import ch.mvurdorf.platform.jooq.tables.pojos.SupporterMailing;
import ch.mvurdorf.platform.jooq.tables.pojos.SupporterMailingRecipient;
import ch.mvurdorf.platform.service.MailService;
import jakarta.mail.MessagingException;
import org.jooq.Condition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static ch.mvurdorf.platform.supporter.SupporterMailingChannel.EMAIL;
import static ch.mvurdorf.platform.supporter.SupporterMailingChannel.POST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SupporterMailingDispatcherTest {

    private static final long MAILING_ID = 9L;

    private final SupporterMailingDao mailingDao = mock(SupporterMailingDao.class);
    private final SupporterMailingAttachmentDao attachmentDao = mock(SupporterMailingAttachmentDao.class);
    private final SupporterMailingRecipientDao recipientDao = mock(SupporterMailingRecipientDao.class);
    private final SupporterService supporterService = mock(SupporterService.class);
    private final MailService mailService = mock(MailService.class);
    private final SupporterMailingDispatcher dispatcher = new SupporterMailingDispatcher(
            mailingDao, attachmentDao, recipientDao, supporterService, mailService,
            new PlatformProperties("https://platform", "https://support", false, null));

    @BeforeEach
    void setUp() {
        var mailing = new SupporterMailing();
        mailing.setId(MAILING_ID);
        mailing.setSubject("Jahreskonzert");
        mailing.setHtml("<p>Hallo {{vorname}}</p>");
        when(mailingDao.findOptionalById(MAILING_ID)).thenReturn(Optional.of(mailing));
        when(attachmentDao.findOptionalById(MAILING_ID)).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("sends the mailing to email recipients and marks them as sent")
    void dispatch_emailRecipients() throws MessagingException {
        var anna = recipient(1L, EMAIL);
        var post = recipient(2L, POST);
        recipients(anna, post);
        supporters(supporter(1L, "Anna", "anna@example.com"));

        dispatcher.dispatch(MAILING_ID);

        verify(mailService).sendSupporterMailing(eq("anna@example.com"), eq("Jahreskonzert"), contains("Hallo Anna"), isNull());
        verify(mailService, never()).sendSupporterMailing(eq(null), anyString(), anyString(), any());
        assertThat(anna.getSentAt()).isNotNull();
        assertThat(anna.getError()).isNull();
        assertThat(post.getSentAt()).isNull();
        verify(recipientDao).update(anna);
        verify(recipientDao, never()).update(post);
    }

    @Test
    @DisplayName("recipient whose supporter no longer exists gets an error")
    void dispatch_missingSupporter() throws MessagingException {
        var gone = recipient(1L, EMAIL);
        recipients(gone);
        supporters();

        dispatcher.dispatch(MAILING_ID);

        assertThat(gone.getError()).isEqualTo("Supporter nicht gefunden");
        assertThat(gone.getSentAt()).isNull();
        verify(recipientDao).update(gone);
        verify(mailService, never()).sendSupporterMailing(anyString(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("a failed send is stored as error on the recipient")
    void dispatch_sendFails() throws MessagingException {
        var anna = recipient(1L, EMAIL);
        recipients(anna);
        supporters(supporter(1L, "Anna", "anna@example.com"));
        doThrow(new MessagingException("mailbox full")).when(mailService).sendSupporterMailing(anyString(), anyString(), anyString(), any());

        dispatcher.dispatch(MAILING_ID);

        assertThat(anna.getError()).isEqualTo("mailbox full");
        assertThat(anna.getSentAt()).isNull();
        assertThat(dispatcher.isRunning(MAILING_ID)).isFalse();
        verify(recipientDao).update(anna);
    }

    private void recipients(SupporterMailingRecipient... recipients) {
        when(recipientDao.fetchByFkSupporterMailing(MAILING_ID)).thenReturn(List.of(recipients));
    }

    private void supporters(SupporterDto... supporters) {
        when(supporterService.fetchAll(any(Condition.class))).thenReturn(List.of(supporters));
    }

    private static SupporterMailingRecipient recipient(Long supporterId, SupporterMailingChannel channel) {
        var recipient = new SupporterMailingRecipient();
        recipient.setFkSupporterMailing(MAILING_ID);
        recipient.setFkSupporter(supporterId);
        recipient.setChannel(channel.name());
        return recipient;
    }

    private static SupporterDto supporter(Long id, String vorname, String email) {
        return new SupporterDto(id, SupporterType.PASSIVMITGLIED, 1000000L + id, "uuid-" + id, "Liebe", vorname, "Muster",
                                "Bahnhofstrasse", "1", "8902", "Urdorf", "CH", email, null, null, null,
                                false, true, null, List.of(), List.of());
    }
}

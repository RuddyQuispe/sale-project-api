package edu.bo.uyunidev.sale.project.modulith.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import edu.bo.uyunidev.sale.project.modulith.notification.config.NotificationProperties;

class EmailNotificationServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailNotificationService service =
            new EmailNotificationService(mailSender, new NotificationProperties("no-reply@sale-project.local"));

    @Test
    void sendsPlainTextEmailFromConfiguredAddress() {
        service.sendEmail("user@example.com", "Reset your password", "Open this link");

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        assertThat(sent.getValue().getFrom()).isEqualTo("no-reply@sale-project.local");
        assertThat(sent.getValue().getTo()).containsExactly("user@example.com");
        assertThat(sent.getValue().getSubject()).isEqualTo("Reset your password");
        assertThat(sent.getValue().getText()).isEqualTo("Open this link");
    }

    @Test
    void mailServerFailureDoesNotReachTheCaller() {
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThatCode(() -> service.sendEmail("user@example.com", "Subject", "Body")).doesNotThrowAnyException();
    }
}

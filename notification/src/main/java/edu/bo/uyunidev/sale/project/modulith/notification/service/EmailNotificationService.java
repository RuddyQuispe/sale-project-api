package edu.bo.uyunidev.sale.project.modulith.notification.service;

import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import edu.bo.uyunidev.sale.project.modulith.notification.config.NotificationProperties;
import edu.bo.uyunidev.sale.project.modulith.notification.spec.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailNotificationService implements NotificationService {

    private final JavaMailSender mailSender;
    private final NotificationProperties properties;

    @Async
    @Override
    public void sendEmail(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(this.properties.mailFrom());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);

        try {
            this.mailSender.send(message);
        } catch (MailException e) {
            log.error("Could not send email '{}'", subject, e);
        }
    }
}

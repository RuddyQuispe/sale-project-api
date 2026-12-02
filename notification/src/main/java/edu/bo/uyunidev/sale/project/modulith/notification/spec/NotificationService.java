package edu.bo.uyunidev.sale.project.modulith.notification.spec;

public interface NotificationService {

    /**
     * Sends a plain-text email in the background. The caller is never blocked nor affected by mail server
     * failures, so response times do not reveal whether an email was actually sent.
     */
    void sendEmail(String to, String subject, String body);
}

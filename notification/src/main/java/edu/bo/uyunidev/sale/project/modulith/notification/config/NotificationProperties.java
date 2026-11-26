package edu.bo.uyunidev.sale.project.modulith.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Notification settings read from {@code app.notification.*}.
 *
 * @param mailFrom sender address of every email
 */
@ConfigurationProperties("app.notification")
public record NotificationProperties(String mailFrom) {
}

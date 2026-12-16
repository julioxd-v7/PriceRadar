package com.priceradar.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "priceradar.mail")
public record MailProperties(
        String sendgridApiKey,
        String fromEmail,
        String fromName,
        String appBaseUrl
) {
    public boolean isConfigured() {
        return sendgridApiKey != null && !sendgridApiKey.isBlank()
                && fromEmail != null && !fromEmail.isBlank();
    }
}

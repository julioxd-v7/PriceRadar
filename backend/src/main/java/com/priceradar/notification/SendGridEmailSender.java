package com.priceradar.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

/**
 * Envio via API v3 do SendGrid (POST /v3/mail/send).
 * A chave vem de SENDGRID_API_KEY e nunca é registrada em log nem exposta ao front-end.
 */
@Component
public class SendGridEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(SendGridEmailSender.class);
    static final String DEFAULT_BASE_URL = "https://api.sendgrid.com";

    private final MailProperties properties;
    private final RestClient client;

    @Autowired
    public SendGridEmailSender(MailProperties properties, RestClient.Builder builder) {
        this(properties, builder, DEFAULT_BASE_URL);
    }

    SendGridEmailSender(MailProperties properties, RestClient.Builder builder, String baseUrl) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(15_000);
        this.client = builder.clone().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public void send(EmailMessage message) {
        if (!properties.isConfigured()) {
            throw new EmailDeliveryException("SendGrid não configurado (defina SENDGRID_API_KEY e MAIL_FROM_EMAIL)");
        }
        Map<String, Object> payload = Map.of(
                "personalizations", List.of(Map.of("to", List.of(Map.of("email", message.to())))),
                "from", Map.of("email", properties.fromEmail(),
                        "name", properties.fromName() == null ? "PriceRadar" : properties.fromName()),
                "subject", message.subject(),
                "content", List.of(
                        Map.of("type", "text/plain", "value", message.textBody()),
                        Map.of("type", "text/html", "value", message.htmlBody())));
        try {
            client.post()
                    .uri("/v3/mail/send")
                    .header("Authorization", "Bearer " + properties.sendgridApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            log.info("E-mail enviado via SendGrid para {}", mask(message.to()));
        } catch (RestClientResponseException e) {
            throw new EmailDeliveryException("SendGrid respondeu HTTP " + e.getStatusCode().value()
                    + summarize(e.getResponseBodyAsString()));
        } catch (ResourceAccessException e) {
            throw new EmailDeliveryException("Falha de conexão com o SendGrid", e);
        }
    }

    private static String summarize(String body) {
        if (body == null || body.isBlank()) return "";
        String compact = body.replaceAll("\\s+", " ");
        return ": " + (compact.length() > 300 ? compact.substring(0, 300) : compact);
    }

    static String mask(String email) {
        int at = email == null ? -1 : email.indexOf('@');
        if (at <= 1) return "***";
        return email.charAt(0) + "***" + email.substring(at);
    }
}

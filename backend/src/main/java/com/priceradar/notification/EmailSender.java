package com.priceradar.notification;

/** Porta de saída para envio de e-mails (implementada pelo SendGrid). */
public interface EmailSender {

    /**
     * @throws EmailDeliveryException quando o provedor recusa ou não responde
     */
    void send(EmailMessage message);
}

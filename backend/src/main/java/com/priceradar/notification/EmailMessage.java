package com.priceradar.notification;

public record EmailMessage(String to, String subject, String textBody, String htmlBody) {
}

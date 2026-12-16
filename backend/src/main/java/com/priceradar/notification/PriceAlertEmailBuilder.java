package com.priceradar.notification;

import com.priceradar.entity.NotificationType;
import com.priceradar.util.Money;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Monta o e-mail de alerta (texto + HTML). Todo conteúdo dinâmico é escapado. */
@Component
public class PriceAlertEmailBuilder {

    private static final Locale PT_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")
            .withZone(ZoneId.of("America/Recife"));

    private final MailProperties properties;

    public PriceAlertEmailBuilder(MailProperties properties) {
        this.properties = properties;
    }

    public record AlertData(
            String to,
            NotificationType type,
            Long productId,
            String productName,
            String imageUrl,
            String store,
            String productUrl,
            String currency,
            BigDecimal previousPrice,
            BigDecimal newPrice,
            BigDecimal targetPrice,
            Instant checkedAt
    ) {
    }

    public EmailMessage build(AlertData d) {
        BigDecimal saved = Money.saved(d.previousPrice(), d.newPrice());
        BigDecimal percent = Money.dropPercent(d.previousPrice(), d.newPrice());
        String headline = d.type() == NotificationType.TARGET_REACHED
                ? "Preço-alvo atingido"
                : "O preço caiu";
        String subject = headline + ": " + shorten(d.productName(), 70) + " por " + money(d.newPrice(), d.currency());
        String detailUrl = properties.appBaseUrl() == null ? null
                : properties.appBaseUrl().replaceAll("/+$", "") + "/products/" + d.productId();

        String text = """
                %s!

                Produto: %s
                Loja: %s
                Preço anterior: %s
                Novo preço: %s
                Valor economizado: %s
                Desconto: %s
                %sVerificado em: %s

                Ver na loja: %s
                %s
                """.formatted(
                headline,
                d.productName(),
                d.store(),
                money(d.previousPrice(), d.currency()),
                money(d.newPrice(), d.currency()),
                money(saved, d.currency()),
                percent == null ? "-" : percent + "%",
                d.targetPrice() == null ? "" : "Seu preço-alvo: " + money(d.targetPrice(), d.currency()) + "\n",
                DATE.format(d.checkedAt()),
                d.productUrl(),
                detailUrl == null ? "" : "Histórico no PriceRadar: " + detailUrl);

        String image = d.imageUrl() != null && d.imageUrl().startsWith("https://")
                ? "<img src=\"" + attr(d.imageUrl()) + "\" alt=\"\" width=\"160\" style=\"max-width:160px;border-radius:12px;display:block;margin:0 auto 16px\">"
                : "";

        String html = """
                <!DOCTYPE html>
                <html lang="pt-BR"><body style="margin:0;background:#0b0b0d;font-family:Inter,Arial,sans-serif;color:#f4f4f5">
                <table width="100%%" cellpadding="0" cellspacing="0" style="padding:32px 12px"><tr><td align="center">
                <table width="560" cellpadding="0" cellspacing="0" style="max-width:560px;background:#16161a;border:1px solid #2a2a30;border-radius:16px;padding:28px">
                <tr><td>
                  <p style="margin:0 0 4px;font-size:12px;letter-spacing:.12em;text-transform:uppercase;color:#a1a1aa">PriceRadar</p>
                  <h1 style="margin:0 0 20px;font-size:22px;color:#22c55e">%s</h1>
                  %s
                  <p style="margin:0 0 4px;font-size:16px;font-weight:600">%s</p>
                  <p style="margin:0 0 20px;font-size:13px;color:#a1a1aa">%s</p>
                  <table width="100%%" cellpadding="8" cellspacing="0" style="font-size:14px;border-top:1px solid #2a2a30">
                    <tr><td style="color:#a1a1aa">Preço anterior</td><td align="right" style="text-decoration:line-through;color:#a1a1aa">%s</td></tr>
                    <tr><td style="color:#a1a1aa">Novo preço</td><td align="right" style="font-size:18px;font-weight:700;color:#22c55e">%s</td></tr>
                    <tr><td style="color:#a1a1aa">Você economiza</td><td align="right">%s (%s)</td></tr>
                    %s
                    <tr><td style="color:#a1a1aa">Verificado em</td><td align="right">%s</td></tr>
                  </table>
                  <p style="margin:24px 0 0;text-align:center">
                    <a href="%s" style="display:inline-block;background:#f4f4f5;color:#0b0b0d;text-decoration:none;padding:12px 22px;border-radius:10px;font-weight:600">Ver produto na loja</a>
                  </p>
                  %s
                </td></tr></table>
                <p style="font-size:11px;color:#71717a;margin-top:16px">Você recebeu este alerta porque monitora este produto no PriceRadar.</p>
                </td></tr></table></body></html>
                """.formatted(
                esc(headline),
                image,
                esc(d.productName()),
                esc(d.store()),
                esc(money(d.previousPrice(), d.currency())),
                esc(money(d.newPrice(), d.currency())),
                esc(money(saved, d.currency())),
                percent == null ? "-" : esc(percent + "%"),
                d.targetPrice() == null ? ""
                        : "<tr><td style=\"color:#a1a1aa\">Seu preço-alvo</td><td align=\"right\">"
                        + esc(money(d.targetPrice(), d.currency())) + "</td></tr>",
                esc(DATE.format(d.checkedAt())),
                attr(d.productUrl()),
                detailUrl == null ? ""
                        : "<p style=\"margin:12px 0 0;text-align:center;font-size:13px\"><a href=\"" + attr(detailUrl)
                        + "\" style=\"color:#a1a1aa\">Ver histórico no PriceRadar</a></p>");

        return new EmailMessage(d.to(), subject, text, html);
    }

    static String money(BigDecimal value, String currency) {
        if (value == null) return "-";
        NumberFormat format = NumberFormat.getCurrencyInstance(PT_BR);
        try {
            format.setCurrency(java.util.Currency.getInstance(currency == null ? "BRL" : currency));
        } catch (IllegalArgumentException ignored) {
            // mantém BRL
        }
        return format.format(value);
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s, "UTF-8");
    }

    private static String attr(String url) {
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
            return "#";
        }
        return HtmlUtils.htmlEscape(url, "UTF-8");
    }

    private static String shorten(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}

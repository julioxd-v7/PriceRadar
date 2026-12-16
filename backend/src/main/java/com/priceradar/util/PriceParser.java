package com.priceradar.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converte valores monetários escritos de formas variadas para BigDecimal com 2 casas.
 * Aceita formatos brasileiros ("R$ 1.299,90") e internacionais ("$1,299.90").
 */
public final class PriceParser {

    public static final BigDecimal MAX_PRICE = new BigDecimal("10000000.00");
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,\\s]\\d{3})*(?:[.,]\\d{1,2})?(?!\\d)");

    private PriceParser() {
    }

    /** Para valores de dados estruturados (JSON-LD, meta tags), que costumam vir em formato de máquina. */
    public static Optional<BigDecimal> parseStructured(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            return validate(new BigDecimal(raw.trim()));
        } catch (NumberFormatException e) {
            return parse(raw);
        }
    }

    /** Para textos exibidos na página, com símbolos de moeda e separadores locais. */
    public static Optional<BigDecimal> parse(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String text = raw.replace('\u00A0', ' ').replace('\u202F', ' ').trim();
        // Se houver símbolo de moeda, o valor relevante vem depois dele (ignora "12x de R$ 10,00").
        int currencyAt = indexOfCurrency(text);
        if (currencyAt >= 0) {
            text = text.substring(currencyAt);
        }
        Matcher m = NUMBER.matcher(text);
        if (!m.find()) {
            return Optional.empty();
        }
        String num = m.group().replaceAll("\\s", "");
        num = num.replaceAll("[.,]+$", "");
        if (num.isEmpty()) {
            return Optional.empty();
        }

        int lastDot = num.lastIndexOf('.');
        int lastComma = num.lastIndexOf(',');
        String normalized;

        if (lastDot >= 0 && lastComma >= 0) {
            char decimal = lastDot > lastComma ? '.' : ',';
            char thousands = decimal == '.' ? ',' : '.';
            normalized = num.replace(String.valueOf(thousands), "").replace(decimal, '.');
        } else if (lastComma >= 0) {
            normalized = resolveSingleSeparator(num, ',');
        } else if (lastDot >= 0) {
            normalized = resolveSingleSeparator(num, '.');
        } else {
            normalized = num;
        }

        try {
            return validate(new BigDecimal(normalized));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static int indexOfCurrency(String text) {
        int best = -1;
        for (String symbol : new String[]{"R$", "US$", "$", "€", "£"}) {
            int i = text.indexOf(symbol);
            if (i >= 0 && (best < 0 || i < best)) {
                best = i;
            }
        }
        return best;
    }

    /**
     * Com um único tipo de separador: é decimal se aparece uma vez e tem 1 ou 2 dígitos depois;
     * caso contrário é separador de milhar.
     */
    private static String resolveSingleSeparator(String num, char sep) {
        int count = (int) num.chars().filter(c -> c == sep).count();
        int digitsAfter = num.length() - num.lastIndexOf(sep) - 1;
        if (count == 1 && (digitsAfter == 1 || digitsAfter == 2)) {
            return num.replace(sep, '.');
        }
        return num.replace(String.valueOf(sep), "");
    }

    private static Optional<BigDecimal> validate(BigDecimal value) {
        if (value.signum() <= 0 || value.compareTo(MAX_PRICE) > 0) {
            return Optional.empty();
        }
        return Optional.of(value.setScale(2, RoundingMode.HALF_UP));
    }
}

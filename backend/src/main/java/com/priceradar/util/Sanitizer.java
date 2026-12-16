package com.priceradar.util;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

/** Sanitização de textos vindos do usuário ou de páginas externas. */
public final class Sanitizer {

    private Sanitizer() {
    }

    /**
     * Remove qualquer marcação HTML, caracteres de controle e espaços redundantes,
     * limitando o tamanho final.
     */
    public static String plainText(String input, int maxLength) {
        if (input == null) {
            return null;
        }
        String cleaned = Jsoup.clean(input, Safelist.none());
        cleaned = org.jsoup.parser.Parser.unescapeEntities(cleaned, false)
                .replaceAll("\\p{Cntrl}", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (cleaned.length() > maxLength) {
            cleaned = cleaned.substring(0, maxLength).trim();
        }
        return cleaned;
    }

    public static String truncate(String input, int maxLength) {
        if (input == null) {
            return null;
        }
        return input.length() > maxLength ? input.substring(0, maxLength) : input;
    }
}

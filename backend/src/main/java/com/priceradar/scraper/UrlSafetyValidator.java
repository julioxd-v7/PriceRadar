package com.priceradar.scraper;

import com.priceradar.scraper.ScrapingException.Reason;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.*;
import java.util.Locale;

/**
 * Valida URLs antes de qualquer requisição feita pelo servidor (proteção contra SSRF).
 * <ul>
 *   <li>Somente http/https, sem credenciais embutidas e em portas padrão;</li>
 *   <li>O host é resolvido e TODOS os endereços precisam ser públicos
 *       (bloqueia loopback, redes privadas, link-local/metadados de nuvem, CGNAT, multicast, ULA IPv6).</li>
 * </ul>
 * A validação é refeita a cada redirecionamento pelo {@link JsoupPageFetcher}.
 */
@Component
public class UrlSafetyValidator {

    public static final int MAX_URL_LENGTH = 2048;

    private final boolean allowPrivateNetworks;
    private final HostResolver resolver;

    @Autowired
    public UrlSafetyValidator(ScraperProperties properties) {
        this(properties.allowPrivateNetworks(), InetAddress::getAllByName);
    }

    UrlSafetyValidator(boolean allowPrivateNetworks, HostResolver resolver) {
        this.allowPrivateNetworks = allowPrivateNetworks;
        this.resolver = resolver;
    }

    /** Valida apenas a forma da URL (sem DNS). Usado no cadastro para responder rápido. */
    public URI parseAndCheckSyntax(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw invalid("Informe a URL do produto");
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() > MAX_URL_LENGTH) {
            throw invalid("URL muito longa");
        }
        URI uri;
        try {
            uri = new URI(trimmed).normalize();
        } catch (URISyntaxException e) {
            throw invalid("URL malformada");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw invalid("Apenas URLs http ou https são aceitas");
        }
        if (uri.getRawUserInfo() != null) {
            throw invalid("URLs com credenciais não são permitidas");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw invalid("URL sem domínio válido");
        }
        int port = uri.getPort();
        if (port != -1 && port != 80 && port != 443 && !allowPrivateNetworks) {
            throw invalid("Porta não permitida");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (!allowPrivateNetworks && (lowerHost.equals("localhost") || lowerHost.endsWith(".localhost")
                || lowerHost.endsWith(".local") || lowerHost.endsWith(".internal"))) {
            throw blocked("Endereço interno não permitido");
        }
        return uri;
    }

    /** Validação completa: sintaxe + resolução DNS + bloqueio de endereços não públicos. */
    public URI validate(String rawUrl) {
        URI uri = parseAndCheckSyntax(rawUrl);
        if (allowPrivateNetworks) {
            return uri;
        }
        InetAddress[] addresses;
        try {
            addresses = resolver.resolve(uri.getHost());
        } catch (UnknownHostException e) {
            throw new ScrapingException(Reason.CONNECTION_ERROR, "Domínio não encontrado: " + uri.getHost(), true, e);
        }
        if (addresses == null || addresses.length == 0) {
            throw new ScrapingException(Reason.CONNECTION_ERROR, "Domínio sem endereços: " + uri.getHost(), true);
        }
        for (InetAddress address : addresses) {
            if (!isPublic(address)) {
                throw blocked("O domínio aponta para um endereço interno ou privado");
            }
        }
        return uri;
    }

    static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] b = address.getAddress();
        if (address instanceof Inet4Address) {
            int first = b[0] & 0xFF;
            int second = b[1] & 0xFF;
            if (first == 0) return false;                                   // 0.0.0.0/8
            if (first == 100 && second >= 64 && second <= 127) return false; // 100.64.0.0/10 (CGNAT)
            if (first == 169 && second == 254) return false;                // 169.254.0.0/16 (metadados)
            if (first == 192 && second == 0 && (b[2] & 0xFF) == 0) return false; // 192.0.0.0/24
            if (first == 198 && (second == 18 || second == 19)) return false;    // 198.18.0.0/15
            if (first >= 224) return false;                                 // multicast/reservado
        } else if (address instanceof Inet6Address) {
            int first = b[0] & 0xFF;
            if ((first & 0xFE) == 0xFC) return false;                       // fc00::/7 (ULA)
            if (first == 0xFE && (b[1] & 0xC0) == 0x80) return false;       // fe80::/10
            // IPv4 mapeado (::ffff:a.b.c.d)
            boolean mapped = true;
            for (int i = 0; i < 10; i++) {
                if (b[i] != 0) { mapped = false; break; }
            }
            if (mapped && (b[10] & 0xFF) == 0xFF && (b[11] & 0xFF) == 0xFF) {
                try {
                    return isPublic(InetAddress.getByAddress(new byte[]{b[12], b[13], b[14], b[15]}));
                } catch (UnknownHostException e) {
                    return false;
                }
            }
        }
        return true;
    }

    private static ScrapingException invalid(String message) {
        return ScrapingException.permanent(Reason.INVALID_URL, message);
    }

    private static ScrapingException blocked(String message) {
        return ScrapingException.permanent(Reason.BLOCKED_BY_POLICY, message);
    }

    @FunctionalInterface
    public interface HostResolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }
}

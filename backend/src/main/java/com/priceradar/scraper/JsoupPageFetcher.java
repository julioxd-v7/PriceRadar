package com.priceradar.scraper;

import com.priceradar.scraper.ScrapingException.Reason;
import org.jsoup.Connection;
import org.jsoup.HttpStatusException;
import org.jsoup.Jsoup;
import org.jsoup.UnsupportedMimeTypeException;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Cliente HTTP baseado em Jsoup com:
 * timeout, limite de tamanho, redirecionamentos validados um a um (anti-SSRF),
 * robots.txt, intervalo mínimo por domínio e novas tentativas limitadas com backoff.
 * <p>
 * Bloqueios (403, CAPTCHA, login obrigatório) NÃO são contornados: a coleta falha
 * e o erro é registrado.
 */
@Component
public class JsoupPageFetcher implements PageFetcher {

    private static final Logger log = LoggerFactory.getLogger(JsoupPageFetcher.class);
    private static final int MAX_REDIRECTS = 5;
    private static final Pattern CHALLENGE_MARKERS = Pattern.compile(
            "captcha|cf-challenge|challenge-platform|are you a robot|não sou um robô|verify you are human|access denied",
            Pattern.CASE_INSENSITIVE);

    private final ScraperProperties properties;
    private final UrlSafetyValidator urlValidator;
    private final RobotsTxtPolicy robotsPolicy;
    private final DomainRateLimiter rateLimiter;

    public JsoupPageFetcher(ScraperProperties properties, UrlSafetyValidator urlValidator,
                            RobotsTxtPolicy robotsPolicy, DomainRateLimiter rateLimiter) {
        this.properties = properties;
        this.urlValidator = urlValidator;
        this.robotsPolicy = robotsPolicy;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public FetchResult fetch(URI uri) {
        int maxAttempts = properties.maxRetries() + 1;
        ScrapingException last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                FetchResult result = fetchOnce(uri);
                return new FetchResult(result.document(), result.finalUri(), attempt);
            } catch (ScrapingException e) {
                last = e;
                if (!e.isRetryable() || attempt == maxAttempts) {
                    break;
                }
                long backoff = properties.retryBackoffMs() * (1L << (attempt - 1));
                log.debug("Tentativa {}/{} falhou para {} ({}). Nova tentativa em {} ms",
                        attempt, maxAttempts, uri.getHost(), e.getMessage(), backoff);
                sleep(backoff);
            }
        }
        throw last;
    }

    private FetchResult fetchOnce(URI start) {
        URI current = start;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            urlValidator.validate(current.toString());
            if (!robotsPolicy.isAllowed(current)) {
                throw ScrapingException.permanent(Reason.BLOCKED_BY_POLICY,
                        "Coleta não permitida pelo robots.txt de " + current.getHost());
            }
            rateLimiter.acquire(current.getHost());

            Connection.Response response = execute(current);
            int status = response.statusCode();

            if (status >= 300 && status < 400) {
                String location = response.header("Location");
                if (location == null || location.isBlank()) {
                    throw new ScrapingException(Reason.HTTP_ERROR, "Redirecionamento sem destino", false);
                }
                current = current.resolve(location.trim());
                continue;
            }
            checkStatus(status, current);
            try {
                Document doc = response.parse();
                detectChallenge(doc, current);
                return new FetchResult(doc, current, 1);
            } catch (IOException e) {
                throw new ScrapingException(Reason.PARSE_ERROR, "Falha ao interpretar o HTML", true, e);
            }
        }
        throw new ScrapingException(Reason.HTTP_ERROR, "Excesso de redirecionamentos", false);
    }

    private Connection.Response execute(URI uri) {
        try {
            return Jsoup.connect(uri.toString())
                    .userAgent(properties.userAgent())
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.6")
                    .timeout(properties.timeoutMs())
                    .maxBodySize(properties.maxBodySizeBytes())
                    .followRedirects(false)
                    .ignoreHttpErrors(true)
                    .execute();
        } catch (SocketTimeoutException e) {
            throw new ScrapingException(Reason.TIMEOUT, "Tempo limite excedido ao acessar " + uri.getHost(), true, e);
        } catch (UnsupportedMimeTypeException e) {
            throw new ScrapingException(Reason.UNSUPPORTED_CONTENT, "O endereço não retornou uma página HTML", false, e);
        } catch (HttpStatusException e) {
            checkStatus(e.getStatusCode(), uri);
            throw new ScrapingException(Reason.HTTP_ERROR, "Erro HTTP " + e.getStatusCode(), false, e);
        } catch (IOException e) {
            throw new ScrapingException(Reason.CONNECTION_ERROR,
                    "Falha de conexão com " + uri.getHost() + ": " + e.getClass().getSimpleName(), true, e);
        }
    }

    private static void checkStatus(int status, URI uri) {
        if (status < 400) {
            return;
        }
        switch (status) {
            case 401, 403 -> throw new ScrapingException(Reason.ACCESS_DENIED,
                    "Acesso negado pela loja (HTTP " + status + "). Bloqueios não são contornados.", false);
            case 404, 410 -> throw new ScrapingException(Reason.NOT_FOUND,
                    "Página do produto não encontrada (HTTP " + status + ")", false);
            case 429 -> throw new ScrapingException(Reason.HTTP_ERROR,
                    "A loja limitou as requisições (HTTP 429)", true);
            default -> throw new ScrapingException(Reason.HTTP_ERROR,
                    "Erro HTTP " + status + " em " + uri.getHost(), status >= 500);
        }
    }

    private static void detectChallenge(Document doc, URI uri) {
        String title = doc.title() == null ? "" : doc.title().toLowerCase(Locale.ROOT);
        boolean captchaForm = !doc.select("form[action*=captcha], iframe[src*=captcha], div.g-recaptcha, div.h-captcha, #challenge-form").isEmpty();
        if (captchaForm || CHALLENGE_MARKERS.matcher(title).find()) {
            throw new ScrapingException(Reason.ACCESS_DENIED,
                    "A loja exibiu uma verificação anti-robô (CAPTCHA) em " + uri.getHost()
                            + ". O PriceRadar não contorna esse tipo de bloqueio.", false);
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

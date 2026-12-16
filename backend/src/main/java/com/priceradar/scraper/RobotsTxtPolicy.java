package com.priceradar.scraper;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Leitura simplificada de robots.txt (grupos User-agent, regras Allow/Disallow com
 * correspondência pelo prefixo mais longo). O resultado é mantido em cache por 12 horas.
 */
@Component
public class RobotsTxtPolicy {

    private static final Logger log = LoggerFactory.getLogger(RobotsTxtPolicy.class);
    private static final Duration TTL = Duration.ofHours(12);
    private static final String BOT_TOKEN = "priceradarbot";

    private final ScraperProperties properties;
    private final UrlSafetyValidator urlValidator;
    private final ConcurrentHashMap<String, CachedRules> cache = new ConcurrentHashMap<>();

    public RobotsTxtPolicy(ScraperProperties properties, UrlSafetyValidator urlValidator) {
        this.properties = properties;
        this.urlValidator = urlValidator;
    }

    public boolean isAllowed(URI uri) {
        if (!properties.respectRobotsTxt()) {
            return true;
        }
        String origin = uri.getScheme() + "://" + uri.getRawAuthority();
        CachedRules cached = cache.get(origin);
        if (cached == null || cached.expiresAt().isBefore(Instant.now())) {
            cached = new CachedRules(load(origin), Instant.now().plus(TTL));
            cache.put(origin, cached);
        }
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        if (uri.getRawQuery() != null) {
            path += "?" + uri.getRawQuery();
        }
        return cached.rules().allows(path);
    }

    private Rules load(String origin) {
        String robotsUrl = origin + "/robots.txt";
        try {
            urlValidator.validate(robotsUrl);
            Connection.Response response = Jsoup.connect(robotsUrl)
                    .userAgent(properties.userAgent())
                    .timeout(properties.timeoutMs())
                    .maxBodySize(512 * 1024)
                    .ignoreContentType(true)
                    .ignoreHttpErrors(true)
                    .followRedirects(false)
                    .execute();
            if (response.statusCode() >= 400) {
                return Rules.ALLOW_ALL; // robots.txt ausente: sem restrições declaradas
            }
            return parse(response.body());
        } catch (Exception e) {
            log.debug("Não foi possível ler {}: {}", robotsUrl, e.getMessage());
            return Rules.ALLOW_ALL;
        }
    }

    /** Interpreta o conteúdo de um robots.txt, priorizando o grupo específico do PriceRadarBot. */
    static Rules parse(String content) {
        List<Rule> specific = new ArrayList<>();
        List<Rule> wildcard = new ArrayList<>();
        boolean specificFound = false;

        List<String> currentAgents = new ArrayList<>();
        boolean lastWasAgent = false;

        for (String rawLine : content.split("\\R")) {
            String line = rawLine.replaceAll("#.*$", "").trim();
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String field = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(colon + 1).trim();

            if (field.equals("user-agent")) {
                if (!lastWasAgent) {
                    currentAgents = new ArrayList<>();
                }
                currentAgents.add(value.toLowerCase(Locale.ROOT));
                lastWasAgent = true;
                continue;
            }
            lastWasAgent = false;
            if (!field.equals("allow") && !field.equals("disallow")) {
                continue;
            }
            boolean allow = field.equals("allow");
            if (!allow && value.isEmpty()) {
                continue; // "Disallow:" vazio = tudo permitido
            }
            Rule rule = new Rule(value, allow);
            for (String agent : currentAgents) {
                if (agent.contains(BOT_TOKEN)) {
                    specific.add(rule);
                    specificFound = true;
                } else if (agent.equals("*")) {
                    wildcard.add(rule);
                }
            }
        }
        return new Rules(specificFound ? specific : wildcard);
    }

    record Rule(String pattern, boolean allow) {
        boolean matches(String path) {
            String p = pattern;
            boolean anchored = p.endsWith("$");
            if (anchored) {
                p = p.substring(0, p.length() - 1);
            }
            String regex = java.util.regex.Pattern.quote(p).replace("*", "\\E.*\\Q");
            return anchored ? path.matches(regex) : path.matches(regex + ".*");
        }
    }

    record Rules(List<Rule> rules) {
        static final Rules ALLOW_ALL = new Rules(List.of());

        boolean allows(String path) {
            Rule best = null;
            for (Rule rule : rules) {
                if (rule.matches(path) && (best == null || rule.pattern().length() > best.pattern().length()
                        || (rule.pattern().length() == best.pattern().length() && rule.allow()))) {
                    best = rule;
                }
            }
            return best == null || best.allow();
        }
    }

    private record CachedRules(Rules rules, Instant expiresAt) {
    }
}

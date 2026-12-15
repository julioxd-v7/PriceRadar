package com.priceradar.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "priceradar.security")
public record SecurityProperties(
        String jwtSecret,
        long jwtExpirationMinutes,
        List<String> corsAllowedOrigins
) {
}

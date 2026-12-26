package com.nexus.erp.security.jwt;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "nexus.security.jwt")
public class JwtProperties {

    /**
     * HMAC-SHA256 signing secret (at least 32 characters).
     */
    private String secret = "nexus-erp-default-jwt-secret-key-change-in-production-2026";

    /**
     * Token expiration in seconds (default 24 hours).
     */
    private long expirationSeconds = 86400L;
}

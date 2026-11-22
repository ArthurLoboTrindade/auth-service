package bes.ucsal.scmaf.authservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "scmaf.jwt")
public record JwtProperties(String emissor, Duration validade, String kid) {}
package com.coworkhub.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class AppSettingsValidator {

    private final String jwtSecret;
    private final long jwtExpirationMinutes;
    private final String clockMode;

    public AppSettingsValidator(
            @Value("${app.jwt.secret}") String jwtSecret,
            @Value("${app.jwt.expiration-minutes}") long jwtExpirationMinutes,
            @Value("${app.reloj.modo}") String clockMode
    ) {
        this.jwtSecret = jwtSecret;
        this.jwtExpirationMinutes = jwtExpirationMinutes;
        this.clockMode = clockMode;
    }

    @PostConstruct
    void validate() {
        if (jwtSecret == null || jwtSecret.isBlank()
                || jwtSecret.trim().getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret debe tener al menos 32 bytes efectivos (256 bits)");
        }
        if (jwtExpirationMinutes < 1 || jwtExpirationMinutes > 1440) {
            throw new IllegalStateException("app.jwt.expiration-minutes debe estar entre 1 y 1440");
        }
        if (!"demo".equalsIgnoreCase(clockMode) && !"sistema".equalsIgnoreCase(clockMode)) {
            throw new IllegalStateException("app.reloj.modo debe ser demo o sistema");
        }
    }
}

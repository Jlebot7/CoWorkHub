package com.coworkhub.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AppSettingsValidator {

    private final String jwtSecret;
    private final String clockMode;

    public AppSettingsValidator(
            @Value("${app.jwt.secret}") String jwtSecret,
            @Value("${app.reloj.modo}") String clockMode
    ) {
        this.jwtSecret = jwtSecret;
        this.clockMode = clockMode;
    }

    @PostConstruct
    void validate() {
        if (jwtSecret == null || jwtSecret.length() < 32) {
            throw new IllegalStateException("app.jwt.secret debe tener al menos 32 caracteres");
        }
        if (!"demo".equalsIgnoreCase(clockMode) && !"sistema".equalsIgnoreCase(clockMode)) {
            throw new IllegalStateException("app.reloj.modo debe ser demo o sistema");
        }
    }
}

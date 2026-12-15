package com.coworkhub.security;

import com.coworkhub.business.exception.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {

    private static final int MAX_TRACKED_KEYS = 10_000;

    private final Clock systemClock;
    private final int maxAttempts;
    private final long windowSeconds;
    private final ConcurrentHashMap<String, AttemptWindow> attempts = new ConcurrentHashMap<>();

    public LoginAttemptService(
            @Qualifier("systemClock") Clock systemClock,
            @Value("${app.security.login.max-attempts:5}") int maxAttempts,
            @Value("${app.security.login.window-seconds:300}") long windowSeconds
    ) {
        this.systemClock = systemClock;
        this.maxAttempts = maxAttempts;
        this.windowSeconds = windowSeconds;
    }

    public void assertAllowed(String clientIp, String username) {
        Instant now = Instant.now(systemClock);
        String key = key(clientIp, username);
        AttemptWindow window = attempts.get(key);
        if (window == null) {
            return;
        }
        if (now.isAfter(window.expiresAt())) {
            attempts.remove(key, window);
            return;
        }
        if (window.failures() >= maxAttempts) {
            throw new TooManyRequestsException("Demasiados intentos fallidos de inicio de sesión. Intente más tarde");
        }
    }

    public void recordFailure(String clientIp, String username) {
        Instant now = Instant.now(systemClock);
        evictExpiredIfNeeded(now);
        String key = key(clientIp, username);
        attempts.compute(key, (k, existing) -> {
            if (existing == null || now.isAfter(existing.expiresAt())) {
                return new AttemptWindow(1, now.plusSeconds(windowSeconds));
            }
            return new AttemptWindow(existing.failures() + 1, existing.expiresAt());
        });
    }

    public void recordSuccess(String clientIp, String username) {
        attempts.remove(key(clientIp, username));
    }

    public void clearAll() {
        attempts.clear();
    }

    private void evictExpiredIfNeeded(Instant now) {
        if (attempts.size() < MAX_TRACKED_KEYS) {
            return;
        }
        for (Map.Entry<String, AttemptWindow> entry : attempts.entrySet()) {
            if (now.isAfter(entry.getValue().expiresAt())) {
                attempts.remove(entry.getKey(), entry.getValue());
            }
        }
        if (attempts.size() >= MAX_TRACKED_KEYS) {
            attempts.clear();
        }
    }

    private static String key(String clientIp, String username) {
        String ip = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim();
        String user = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        return ip + "|" + user;
    }

    private record AttemptWindow(int failures, Instant expiresAt) {
    }
}

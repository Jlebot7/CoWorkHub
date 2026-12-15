package com.coworkhub.security;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenRevocationService {

    private final Clock systemClock;
    private final ConcurrentHashMap<String, Instant> revokedTokens = new ConcurrentHashMap<>();

    public TokenRevocationService(@Qualifier("systemClock") Clock systemClock) {
        this.systemClock = systemClock;
    }

    public void revoke(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        Instant now = Instant.now(systemClock);
        purgeExpired(now);
        Instant expiry = expiresAt != null ? expiresAt : now.plusSeconds(3600);
        if (expiry.isAfter(now)) {
            revokedTokens.put(jti, expiry);
        }
    }

    public boolean isRevoked(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        Instant expiry = revokedTokens.get(jti);
        if (expiry == null) {
            return false;
        }
        Instant now = Instant.now(systemClock);
        if (!expiry.isAfter(now)) {
            revokedTokens.remove(jti, expiry);
            return false;
        }
        return true;
    }

    private void purgeExpired(Instant now) {
        for (Map.Entry<String, Instant> entry : revokedTokens.entrySet()) {
            if (!entry.getValue().isAfter(now)) {
                revokedTokens.remove(entry.getKey(), entry.getValue());
            }
        }
    }
}

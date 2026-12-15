package com.coworkhub.security;

import com.coworkhub.persistence.entity.UserAccount;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class TokenService {

    public static final String ISSUER = "coworkhub";

    private final JwtEncoder encoder;
    private final Clock systemClock;
    private final long expirationMinutes;

    public TokenService(
            JwtEncoder encoder,
            @Qualifier("systemClock") Clock systemClock,
            @Value("${app.jwt.expiration-minutes}") long expirationMinutes
    ) {
        this.encoder = encoder;
        this.systemClock = systemClock;
        this.expirationMinutes = expirationMinutes;
    }

    public String emit(UserAccount account) {
        Instant now = Instant.now(systemClock);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .id(UUID.randomUUID().toString())
                .subject(account.getUsername())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(expirationMinutes * 60))
                .claim("role", account.getRole().name());
        if (account.getMember() != null) {
            claims.claim("memberId", account.getMember().getId());
        }
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims.build()
        )).getTokenValue();
    }
}

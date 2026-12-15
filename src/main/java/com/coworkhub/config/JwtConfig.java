package com.coworkhub.config;

import com.coworkhub.persistence.entity.Role;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.coworkhub.security.TokenRevocationService;
import com.coworkhub.security.TokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Configuration
public class JwtConfig {

    private static final OAuth2Error INVALID_TOKEN = new OAuth2Error("invalid_token", "Token JWT inválido o revocado", null);

    @Bean
    SecretKey jwtSecretKey(@Value("${app.jwt.secret}") String secret) {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtDecoder jwtDecoder(
            SecretKey jwtSecretKey,
            TokenRevocationService tokenRevocationService,
            UserAccountRepository userAccounts
    ) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        OAuth2TokenValidator<Jwt> defaultValidator = JwtValidators.createDefaultWithIssuer(TokenService.ISSUER);
        OAuth2TokenValidator<Jwt> accountAndRevocationValidator = jwt -> {
            String jti = jwt.getId();
            if (jti == null || jti.isBlank() || tokenRevocationService.isRevoked(jti)) {
                return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
            }
            String subject = jwt.getSubject();
            String roleClaim = jwt.getClaimAsString("role");
            if (subject == null || subject.isBlank() || roleClaim == null || roleClaim.isBlank()) {
                return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
            }
            Role tokenRole;
            try {
                tokenRole = Role.valueOf(roleClaim);
            } catch (IllegalArgumentException ex) {
                return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
            }
            Optional<UserAccount> account = userAccounts.findByUsernameIgnoreCase(subject);
            if (account.isEmpty() || account.get().getRole() != tokenRole) {
                return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
            }
            return OAuth2TokenValidatorResult.success();
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(defaultValidator, accountAndRevocationValidator));
        return decoder;
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableSecret<>(jwtSecretKey));
    }
}

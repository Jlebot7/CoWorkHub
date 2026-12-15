package com.coworkhub.security;

import com.coworkhub.persistence.entity.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CurrentUser {

    public String username() {
        Authentication authentication = authentication();
        return authentication == null ? null : authentication.getName();
    }

    public Role role() {
        Authentication authentication = authentication();
        if (authentication == null) {
            return null;
        }
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return parseRole(jwt.getClaimAsString("role"));
        }
        return authentication.getAuthorities().stream()
                .map(granted -> granted.getAuthority().replace("ROLE_", ""))
                .map(CurrentUser::parseRole)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    public Long memberId() {
        Authentication authentication = authentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            Object claim = jwt.getClaim("memberId");
            if (claim instanceof Number number) {
                return number.longValue();
            }
        }
        return null;
    }

    public Optional<Jwt> jwt() {
        Authentication authentication = authentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return Optional.of(jwt);
        }
        return Optional.empty();
    }

    private static Role parseRole(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Role.valueOf(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}

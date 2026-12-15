package com.coworkhub.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SecurityAuditLogger {

    private static final Logger AUDIT = LoggerFactory.getLogger("SECURITY_AUDIT");
    private static final int MAX_FIELD_LENGTH = 120;

    public void loginSuccess(String username, String role, String clientIp) {
        AUDIT.info("event=LOGIN_SUCCESS user={} role={} ip={}",
                sanitize(username), sanitize(role), sanitize(clientIp));
    }

    public void loginFailure(String username, String clientIp, String reason) {
        AUDIT.warn("event=LOGIN_FAILURE user={} ip={} reason={}",
                sanitize(username), sanitize(clientIp), sanitize(reason));
    }

    public void loginRateLimited(String username, String clientIp) {
        AUDIT.warn("event=LOGIN_RATE_LIMITED user={} ip={}",
                sanitize(username), sanitize(clientIp));
    }

    public void logout(String username) {
        AUDIT.info("event=LOGOUT user={}", sanitize(username));
    }

    public void unauthorizedAccess(String method, String path, String clientIp) {
        AUDIT.warn("event=AUTH_REQUIRED method={} path={} ip={}",
                sanitize(method), sanitize(path), sanitize(clientIp));
    }

    public void accessDenied(String username, String method, String path, String clientIp) {
        AUDIT.warn("event=ACCESS_DENIED user={} method={} path={} ip={}",
                sanitize(username), sanitize(method), sanitize(path), sanitize(clientIp));
    }

    public void adminAction(String actor, String action, String target) {
        AUDIT.info("event=ADMIN_ACTION actor={} action={} target={}",
                sanitize(actor), sanitize(action), sanitize(target));
    }

    public void unexpectedError(String method, String path, Throwable ex) {
        AUDIT.error("event=UNEXPECTED_ERROR method={} path={} type={}",
                sanitize(method), sanitize(path), ex == null ? "unknown" : ex.getClass().getSimpleName(), ex);
    }

    public static String sanitize(String raw) {
        if (raw == null || raw.isBlank()) {
            return "-";
        }
        String cleaned = raw.replaceAll("[\\r\\n\\t\\p{Cntrl}]", "_").trim();
        if (cleaned.length() > MAX_FIELD_LENGTH) {
            return cleaned.substring(0, MAX_FIELD_LENGTH);
        }
        return cleaned.isEmpty() ? "-" : cleaned;
    }
}

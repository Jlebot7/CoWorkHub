package com.coworkhub.security;

import com.coworkhub.business.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

@Component
public class JsonAuthHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;
    private final SecurityAuditLogger auditLogger;
    private final CurrentUser currentUser;

    public JsonAuthHandlers(ObjectMapper objectMapper, SecurityAuditLogger auditLogger, CurrentUser currentUser) {
        this.objectMapper = objectMapper;
        this.auditLogger = auditLogger;
        this.currentUser = currentUser;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        auditLogger.unauthorizedAccess(request.getMethod(), request.getRequestURI(), request.getRemoteAddr());
        write(response, HttpServletResponse.SC_UNAUTHORIZED, ErrorResponse.of("Debe autenticarse para acceder a este recurso", "AUTH"));
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException)
            throws IOException {
        auditLogger.accessDenied(currentUser.username(), request.getMethod(), request.getRequestURI(), request.getRemoteAddr());
        write(response, HttpServletResponse.SC_FORBIDDEN, ErrorResponse.of("No tiene permiso para esta operación", "RN-13"));
    }

    private void write(HttpServletResponse response, int status, ErrorResponse body) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}

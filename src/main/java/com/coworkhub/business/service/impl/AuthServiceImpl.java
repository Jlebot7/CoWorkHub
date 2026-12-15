package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.LoginRequest;
import com.coworkhub.business.dto.LoginResponse;
import com.coworkhub.business.dto.PerfilResponse;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.exception.TooManyRequestsException;
import com.coworkhub.business.service.AuthService;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.coworkhub.security.CurrentUser;
import com.coworkhub.security.LoginAttemptService;
import com.coworkhub.security.SecurityAuditLogger;
import com.coworkhub.security.TokenRevocationService;
import com.coworkhub.security.TokenService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final CurrentUser currentUser;
    private final LoginAttemptService loginAttemptService;
    private final TokenRevocationService tokenRevocationService;
    private final SecurityAuditLogger auditLogger;
    private final String dummyPasswordHash;

    public AuthServiceImpl(
            UserAccountRepository accounts,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            CurrentUser currentUser,
            LoginAttemptService loginAttemptService,
            TokenRevocationService tokenRevocationService,
            SecurityAuditLogger auditLogger
    ) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.currentUser = currentUser;
        this.loginAttemptService = loginAttemptService;
        this.tokenRevocationService = tokenRevocationService;
        this.auditLogger = auditLogger;
        this.dummyPasswordHash = passwordEncoder.encode("coworkhub-dummy-timing-guard-password");
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request, String clientIp) {
        String username = request.usuario().trim();
        try {
            loginAttemptService.assertAllowed(clientIp, username);
        } catch (TooManyRequestsException ex) {
            auditLogger.loginRateLimited(username, clientIp);
            throw ex;
        }

        Optional<UserAccount> maybeAccount = accounts.findByUsernameIgnoreCase(username);
        if (maybeAccount.isEmpty()) {
            passwordEncoder.matches(request.contrasena(), dummyPasswordHash);
            loginAttemptService.recordFailure(clientIp, username);
            auditLogger.loginFailure(username, clientIp, "unknown_user");
            throw new BadCredentialsException("Usuario o contraseña inválidos");
        }

        UserAccount account = maybeAccount.get();
        if (!passwordEncoder.matches(request.contrasena(), account.getPassword())) {
            loginAttemptService.recordFailure(clientIp, username);
            auditLogger.loginFailure(account.getUsername(), clientIp, "bad_password");
            throw new BadCredentialsException("Usuario o contraseña inválidos");
        }

        loginAttemptService.recordSuccess(clientIp, username);
        auditLogger.loginSuccess(account.getUsername(), account.getRole().name(), clientIp);
        Long memberId = account.getMember() == null ? null : account.getMember().getId();
        return new LoginResponse(tokenService.emit(account), account.getUsername(), account.getRole().name(), memberId);
    }

    @Override
    public void logout() {
        currentUser.jwt().ifPresent(jwt -> tokenRevocationService.revoke(jwt.getId(), jwt.getExpiresAt()));
        auditLogger.logout(currentUser.username());
    }

    @Override
    @Transactional(readOnly = true)
    public PerfilResponse perfil() {
        UserAccount account = accounts.findByUsernameIgnoreCase(currentUser.username())
                .orElseThrow(() -> new NotFoundException("No existe el usuario autenticado"));
        String nombre = account.getMember() == null ? null : account.getMember().getFullName();
        Long memberId = account.getMember() == null ? null : account.getMember().getId();
        return new PerfilResponse(account.getUsername(), account.getRole().name(), memberId, nombre);
    }
}

package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.LoginRequest;
import com.coworkhub.business.dto.LoginResponse;
import com.coworkhub.business.dto.PerfilResponse;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.service.AuthService;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.coworkhub.security.CurrentUser;
import com.coworkhub.security.TokenService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final CurrentUser currentUser;

    public AuthServiceImpl(
            UserAccountRepository accounts,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            CurrentUser currentUser
    ) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.currentUser = currentUser;
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        UserAccount account = accounts.findByUsernameIgnoreCase(request.usuario())
                .orElseThrow(() -> new BadCredentialsException("Usuario o contraseña inválidos"));
        if (!passwordEncoder.matches(request.contrasena(), account.getPassword())) {
            throw new BadCredentialsException("Usuario o contraseña inválidos");
        }
        Long memberId = account.getMember() == null ? null : account.getMember().getId();
        return new LoginResponse(tokenService.emit(account), account.getUsername(), account.getRole().name(), memberId);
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

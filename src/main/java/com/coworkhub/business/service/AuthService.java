package com.coworkhub.business.service;

import com.coworkhub.business.dto.LoginRequest;
import com.coworkhub.business.dto.LoginResponse;
import com.coworkhub.business.dto.PerfilResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);
    PerfilResponse perfil();
}

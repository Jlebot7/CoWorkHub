package com.coworkhub.business.dto;

public record LoginResponse(String token, String usuario, String rol, Long miembroId) {
}

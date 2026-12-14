package com.coworkhub.business.dto;

import java.time.Instant;

public record ErrorResponse(String error, String codigo, Instant timestamp) {

    public static ErrorResponse of(String error, String codigo) {
        return new ErrorResponse(error, codigo, Instant.now());
    }
}

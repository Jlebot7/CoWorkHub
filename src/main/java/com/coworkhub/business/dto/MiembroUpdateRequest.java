package com.coworkhub.business.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MiembroUpdateRequest(
        @NotBlank String documento,
        @NotBlank String nombre,
        @NotBlank @Email String email,
        @NotNull Long planId
) {
}

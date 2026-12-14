package com.coworkhub.business.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MiembroRequest(
        @NotBlank String documento,
        @NotBlank String nombre,
        @NotBlank @Email String email,
        @NotNull Long planId,
        @NotBlank String usuario,
        @NotBlank @Size(min = 6) String contrasena
) {
}

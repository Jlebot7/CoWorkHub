package com.coworkhub.business.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MiembroRequest(
        @NotBlank @Size(max = 30) String documento,
        @NotBlank @Size(max = 120) String nombre,
        @NotBlank @Email @Size(max = 120) String email,
        @NotNull Long planId,
        @NotBlank @Size(max = 60) String usuario,
        @NotBlank @Size(min = 6, max = 72) String contrasena
) {
}

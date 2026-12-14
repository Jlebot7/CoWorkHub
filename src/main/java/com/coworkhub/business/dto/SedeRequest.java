package com.coworkhub.business.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record SedeRequest(
        @NotBlank String nombre,
        @NotBlank String ciudad,
        @NotBlank String direccion,
        @NotNull LocalTime horaApertura,
        @NotNull LocalTime horaCierre
) {
}

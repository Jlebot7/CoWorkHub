package com.coworkhub.business.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record PlanRequest(
        @NotBlank String nombre,
        @NotNull @Min(0) Integer horasIncluidas,
        @NotNull @DecimalMin("0.00") BigDecimal descuentoExcedente,
        @NotNull @Min(1) Integer maxReservasActivas
) {
}

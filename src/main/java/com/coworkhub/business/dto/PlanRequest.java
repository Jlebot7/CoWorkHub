package com.coworkhub.business.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PlanRequest(
        @NotBlank @Size(max = 80) String nombre,
        @NotNull @Min(0) @Max(744) Integer horasIncluidas,
        @NotNull @DecimalMin("0.00") @DecimalMax("1.00") BigDecimal descuentoExcedente,
        @NotNull @Min(1) @Max(100) Integer maxReservasActivas
) {
}

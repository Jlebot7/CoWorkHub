package com.coworkhub.business.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ServicioRequest(
        @NotBlank @Size(max = 80) String nombre,
        @NotNull @DecimalMin("0.00") @DecimalMax("99999999.99") BigDecimal precioUnitario
) {
}

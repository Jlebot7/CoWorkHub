package com.coworkhub.business.dto;

import com.coworkhub.persistence.entity.RoomType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record SalaRequest(
        @NotBlank @Size(max = 120) String nombre,
        @NotNull RoomType tipo,
        @NotNull @Min(1) @Max(1000) Integer capacidad,
        @NotNull @DecimalMin("0.00") @DecimalMax("99999999.99") BigDecimal tarifaHora,
        Boolean activa,
        @NotNull Long sedeId,
        @Size(max = 50) List<Long> equipamientoIds
) {
}

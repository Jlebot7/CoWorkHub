package com.coworkhub.business.dto;

import com.coworkhub.persistence.entity.RoomType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record SalaRequest(
        @NotBlank String nombre,
        @NotNull RoomType tipo,
        @NotNull @Min(1) Integer capacidad,
        @NotNull @DecimalMin("0.00") BigDecimal tarifaHora,
        Boolean activa,
        @NotNull Long sedeId,
        List<Long> equipamientoIds
) {
}

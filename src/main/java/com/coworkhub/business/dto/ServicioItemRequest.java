package com.coworkhub.business.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ServicioItemRequest(
        @NotNull Long servicioId,
        @NotNull @Min(1) Integer cantidad
) {
}

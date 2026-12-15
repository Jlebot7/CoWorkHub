package com.coworkhub.business.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public record ReservaRequest(
        Long miembroId,
        @NotNull Long salaId,
        @NotNull LocalDateTime inicio,
        @NotNull LocalDateTime fin,
        @NotNull @Min(1) @Max(1000) Integer asistentes,
        @Size(max = 50) List<@Valid ServicioItemRequest> servicios
) {
}

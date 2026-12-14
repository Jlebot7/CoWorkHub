package com.coworkhub.business.dto;

import com.coworkhub.persistence.entity.RoomType;

import java.math.BigDecimal;
import java.util.List;

public record SalaResponse(
        Long id,
        String nombre,
        RoomType tipo,
        Integer capacidad,
        BigDecimal tarifaHora,
        boolean activa,
        Long sedeId,
        String sedeNombre,
        List<EquipamientoResponse> equipamientos
) {
}

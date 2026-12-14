package com.coworkhub.business.dto;

import java.math.BigDecimal;

public record ConsumoResponse(
        Long miembroId,
        String mes,
        BigDecimal horasIncluidas,
        BigDecimal horasUsadas,
        BigDecimal horasRestantes,
        BigDecimal horasExcedentes
) {
}

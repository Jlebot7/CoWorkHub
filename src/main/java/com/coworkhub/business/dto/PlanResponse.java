package com.coworkhub.business.dto;

import java.math.BigDecimal;

public record PlanResponse(Long id, String nombre, Integer horasIncluidas, BigDecimal descuentoExcedente, Integer maxReservasActivas) {
}

package com.coworkhub.business.dto;

import java.math.BigDecimal;

public record ServicioResponse(Long id, String nombre, BigDecimal precioUnitario) {
}

package com.coworkhub.business.dto;

import java.math.BigDecimal;

public record ReservaItemResponse(Long servicioId, String nombre, Integer cantidad, BigDecimal precioAplicado) {
}

package com.coworkhub.business.dto;

import jakarta.validation.constraints.NotBlank;

public record EquipamientoRequest(@NotBlank String nombre) {
}

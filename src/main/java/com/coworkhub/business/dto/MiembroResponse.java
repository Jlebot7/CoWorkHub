package com.coworkhub.business.dto;

import com.coworkhub.persistence.entity.MemberStatus;

public record MiembroResponse(
        Long id,
        String documento,
        String nombre,
        String email,
        MemberStatus estado,
        Long planId,
        String planNombre,
        String usuario
) {
}

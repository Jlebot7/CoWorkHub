package com.coworkhub.business.service;

import com.coworkhub.business.dto.EquipamientoRequest;
import com.coworkhub.business.dto.EquipamientoResponse;

import java.util.List;

public interface EquipamientoService {
    List<EquipamientoResponse> listar();
    EquipamientoResponse obtener(Long id);
    EquipamientoResponse crear(EquipamientoRequest request);
    EquipamientoResponse actualizar(Long id, EquipamientoRequest request);
    void eliminar(Long id);
}

package com.coworkhub.business.service;

import com.coworkhub.business.dto.PlanRequest;
import com.coworkhub.business.dto.PlanResponse;

import java.util.List;

public interface PlanService {
    List<PlanResponse> listar();
    PlanResponse obtener(Long id);
    PlanResponse crear(PlanRequest request);
    PlanResponse actualizar(Long id, PlanRequest request);
    void eliminar(Long id);
}

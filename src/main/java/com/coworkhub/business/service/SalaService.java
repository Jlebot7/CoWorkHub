package com.coworkhub.business.service;

import com.coworkhub.business.dto.SalaRequest;
import com.coworkhub.business.dto.SalaResponse;

import java.util.List;

public interface SalaService {
    List<SalaResponse> listar(Long sedeId);
    SalaResponse obtener(Long id);
    SalaResponse crear(SalaRequest request);
    SalaResponse actualizar(Long id, SalaRequest request);
    void eliminar(Long id);
}

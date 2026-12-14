package com.coworkhub.business.service;

import com.coworkhub.business.dto.SedeRequest;
import com.coworkhub.business.dto.SedeResponse;

import java.util.List;

public interface SedeService {
    List<SedeResponse> listar();
    SedeResponse obtener(Long id);
    SedeResponse crear(SedeRequest request);
    SedeResponse actualizar(Long id, SedeRequest request);
    void eliminar(Long id);
}

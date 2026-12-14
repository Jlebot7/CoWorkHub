package com.coworkhub.business.service;

import com.coworkhub.business.dto.ServicioRequest;
import com.coworkhub.business.dto.ServicioResponse;

import java.util.List;

public interface ServicioAdicionalService {
    List<ServicioResponse> listar();
    ServicioResponse obtener(Long id);
    ServicioResponse crear(ServicioRequest request);
    ServicioResponse actualizar(Long id, ServicioRequest request);
    void eliminar(Long id);
}

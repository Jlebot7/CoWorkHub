package com.coworkhub.business.service;

import com.coworkhub.business.dto.ConsumoResponse;
import com.coworkhub.business.dto.MiembroRequest;
import com.coworkhub.business.dto.MiembroResponse;
import com.coworkhub.business.dto.MiembroUpdateRequest;
import com.coworkhub.persistence.entity.MemberStatus;

import java.time.YearMonth;
import java.util.List;

public interface MiembroService {
    List<MiembroResponse> listar(String nombre, MemberStatus estado);
    MiembroResponse obtener(Long id);
    MiembroResponse crear(MiembroRequest request);
    MiembroResponse actualizar(Long id, MiembroUpdateRequest request);
    MiembroResponse suspender(Long id);
    MiembroResponse activar(Long id);
    void eliminar(Long id);
    ConsumoResponse consumo(Long id, YearMonth mes);
}

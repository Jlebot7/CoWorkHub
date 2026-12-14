package com.coworkhub.business.service;

import com.coworkhub.business.dto.SalaResponse;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface DisponibilidadService {
    List<SalaResponse> salasLibres(Long sedeId, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin,
                                   Integer capacidadMinima, List<Long> equipamientoIds);
}

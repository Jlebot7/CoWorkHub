package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.SedeRequest;
import com.coworkhub.business.dto.SedeResponse;
import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.service.SedeService;
import com.coworkhub.business.support.Mappers;
import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.repository.LocationRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class SedeServiceImpl implements SedeService {

    private final LocationRepository locations;
    private final RoomRepository rooms;

    public SedeServiceImpl(LocationRepository locations, RoomRepository rooms) {
        this.locations = locations;
        this.rooms = rooms;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SedeResponse> listar() {
        return locations.findAll().stream().map(Mappers::sede).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SedeResponse obtener(Long id) {
        return Mappers.sede(find(id));
    }

    @Override
    public SedeResponse crear(SedeRequest request) {
        assertUniqueName(request.nombre(), null);
        Location location = new Location();
        apply(location, request);
        return Mappers.sede(locations.save(location));
    }

    @Override
    public SedeResponse actualizar(Long id, SedeRequest request) {
        Location location = find(id);
        assertUniqueName(request.nombre(), id);
        apply(location, request);
        return Mappers.sede(location);
    }

    @Override
    public void eliminar(Long id) {
        Location location = find(id);
        if (rooms.existsByLocation_Id(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar una sede que tiene salas");
        }
        locations.delete(location);
    }

    private Location find(Long id) {
        return locations.findById(id).orElseThrow(() -> new NotFoundException("No existe la sede " + id));
    }

    private void assertUniqueName(String nombre, Long id) {
        String normalized = nombre.trim();
        boolean exists = id == null
                ? locations.existsByNameIgnoreCase(normalized)
                : locations.existsByNameIgnoreCaseAndIdNot(normalized, id);
        if (exists) {
            throw new BusinessRuleException("RN-11", "Ya existe una sede con ese nombre");
        }
    }

    private void apply(Location location, SedeRequest request) {
        if (!request.horaCierre().isAfter(request.horaApertura())) {
            throw new BusinessRuleException("RN-11", "La hora de cierre debe ser posterior a la de apertura");
        }
        location.setName(request.nombre().trim());
        location.setCity(request.ciudad().trim());
        location.setAddress(request.direccion().trim());
        location.setOpeningTime(request.horaApertura());
        location.setClosingTime(request.horaCierre());
    }
}

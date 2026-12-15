package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.EquipamientoRequest;
import com.coworkhub.business.dto.EquipamientoResponse;
import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.service.EquipamientoService;
import com.coworkhub.business.support.Mappers;
import com.coworkhub.persistence.entity.Equipment;
import com.coworkhub.persistence.repository.EquipmentRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class EquipamientoServiceImpl implements EquipamientoService {

    private final EquipmentRepository equipment;
    private final RoomRepository rooms;

    public EquipamientoServiceImpl(EquipmentRepository equipment, RoomRepository rooms) {
        this.equipment = equipment;
        this.rooms = rooms;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipamientoResponse> listar() {
        return equipment.findAll().stream().map(Mappers::equipamiento).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public EquipamientoResponse obtener(Long id) {
        return Mappers.equipamiento(find(id));
    }

    @Override
    public EquipamientoResponse crear(EquipamientoRequest request) {
        assertUnique(request.nombre(), null);
        Equipment entity = new Equipment();
        entity.setName(request.nombre().trim());
        return Mappers.equipamiento(equipment.save(entity));
    }

    @Override
    public EquipamientoResponse actualizar(Long id, EquipamientoRequest request) {
        Equipment entity = find(id);
        assertUnique(request.nombre(), id);
        entity.setName(request.nombre().trim());
        return Mappers.equipamiento(entity);
    }

    @Override
    public void eliminar(Long id) {
        Equipment entity = find(id);
        if (rooms.existsByEquipment_Id(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar un equipamiento asignado a una sala");
        }
        equipment.delete(entity);
    }

    private Equipment find(Long id) {
        return equipment.findById(id).orElseThrow(() -> new NotFoundException("No existe el equipamiento " + id));
    }

    private void assertUnique(String nombre, Long id) {
        String normalized = nombre.trim();
        boolean exists = id == null
                ? equipment.existsByNameIgnoreCase(normalized)
                : equipment.existsByNameIgnoreCaseAndIdNot(normalized, id);
        if (exists) {
            throw new BusinessRuleException("RN-11", "Ya existe un equipamiento con ese nombre");
        }
    }
}

package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.SalaRequest;
import com.coworkhub.business.dto.SalaResponse;
import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.service.SalaService;
import com.coworkhub.business.support.BookingPolicy;
import com.coworkhub.business.support.Mappers;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.persistence.entity.Equipment;
import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.EquipmentRepository;
import com.coworkhub.persistence.repository.LocationRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class SalaServiceImpl implements SalaService {

    private final RoomRepository rooms;
    private final LocationRepository locations;
    private final EquipmentRepository equipment;
    private final BookingRepository bookings;
    private final BookingPolicy policy;

    public SalaServiceImpl(
            RoomRepository rooms,
            LocationRepository locations,
            EquipmentRepository equipment,
            BookingRepository bookings,
            BookingPolicy policy
    ) {
        this.rooms = rooms;
        this.locations = locations;
        this.equipment = equipment;
        this.bookings = bookings;
        this.policy = policy;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalaResponse> listar(Long sedeId) {
        List<Room> list = sedeId == null ? rooms.findAllBy() : rooms.findByLocation_Id(sedeId);
        return list.stream().map(Mappers::sala).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SalaResponse obtener(Long id) {
        return Mappers.sala(find(id));
    }

    @Override
    public SalaResponse crear(SalaRequest request) {
        Location location = locations.findById(request.sedeId())
                .orElseThrow(() -> new NotFoundException("No existe la sede " + request.sedeId()));
        assertUniqueName(location.getId(), request.nombre(), null);
        Room room = new Room();
        apply(room, request, location);
        return Mappers.sala(rooms.save(room));
    }

    @Override
    public SalaResponse actualizar(Long id, SalaRequest request) {
        Room room = find(id);
        Location location = locations.findById(request.sedeId())
                .orElseThrow(() -> new NotFoundException("No existe la sede " + request.sedeId()));
        assertUniqueName(location.getId(), request.nombre(), id);
        apply(room, request, location);
        return Mappers.sala(room);
    }

    @Override
    public void eliminar(Long id) {
        Room room = find(id);
        if (bookings.existsByRoom_IdAndStatusInAndStartTimeAfter(
                id,
                List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED),
                policy.now()
        )) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar una sala con reservas futuras");
        }
        rooms.delete(room);
    }

    private Room find(Long id) {
        return rooms.findById(id).orElseThrow(() -> new NotFoundException("No existe la sala " + id));
    }

    private void assertUniqueName(Long sedeId, String nombre, Long id) {
        String normalized = nombre.trim();
        boolean exists = id == null
                ? rooms.existsByLocation_IdAndNameIgnoreCase(sedeId, normalized)
                : rooms.existsByLocation_IdAndNameIgnoreCaseAndIdNot(sedeId, normalized, id);
        if (exists) {
            throw new BusinessRuleException("RN-11", "Ya existe una sala con ese nombre en la sede");
        }
    }

    private void apply(Room room, SalaRequest request, Location location) {
        room.setName(request.nombre().trim());
        room.setType(request.tipo());
        room.setCapacity(request.capacidad());
        room.setHourlyRate(request.tarifaHora());
        room.setActive(request.activa() == null || request.activa());
        room.setLocation(location);
        Set<Equipment> assigned = new HashSet<>();
        if (request.equipamientoIds() != null) {
            for (Long equipmentId : request.equipamientoIds()) {
                assigned.add(equipment.findById(equipmentId)
                        .orElseThrow(() -> new NotFoundException("No existe el equipamiento " + equipmentId)));
            }
        }
        room.setEquipment(assigned);
    }
}

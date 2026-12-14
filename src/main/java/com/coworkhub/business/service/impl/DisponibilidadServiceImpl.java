package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.SalaResponse;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.service.DisponibilidadService;
import com.coworkhub.business.support.Mappers;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.persistence.entity.Equipment;
import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.LocationRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class DisponibilidadServiceImpl implements DisponibilidadService {

    private final LocationRepository locations;
    private final RoomRepository rooms;
    private final BookingRepository bookings;

    public DisponibilidadServiceImpl(LocationRepository locations, RoomRepository rooms, BookingRepository bookings) {
        this.locations = locations;
        this.rooms = rooms;
        this.bookings = bookings;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalaResponse> salasLibres(
            Long sedeId,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            Integer capacidadMinima,
            List<Long> equipamientoIds
    ) {
        Location location = locations.findById(sedeId)
                .orElseThrow(() -> new NotFoundException("No existe la sede " + sedeId));
        if (horaInicio.isBefore(location.getOpeningTime()) || horaFin.isAfter(location.getClosingTime())
                || !horaFin.isAfter(horaInicio)) {
            return List.of();
        }
        LocalDateTime start = fecha.atTime(horaInicio);
        LocalDateTime end = fecha.atTime(horaFin);
        Set<Long> required = equipamientoIds == null ? Set.of() : new HashSet<>(equipamientoIds);
        return rooms.findByLocation_Id(sedeId).stream()
                .filter(Room::isActive)
                .filter(room -> capacidadMinima == null || room.getCapacity() >= capacidadMinima)
                .filter(room -> hasEquipment(room, required))
                .filter(room -> !bookings.existsOverlap(
                        room.getId(),
                        start,
                        end,
                        List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED)
                ))
                .map(Mappers::sala)
                .toList();
    }

    private boolean hasEquipment(Room room, Set<Long> required) {
        if (required.isEmpty()) {
            return true;
        }
        Set<Long> ids = new HashSet<>();
        for (Equipment item : room.getEquipment()) {
            ids.add(item.getId());
        }
        return ids.containsAll(required);
    }
}

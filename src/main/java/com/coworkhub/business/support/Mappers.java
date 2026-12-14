package com.coworkhub.business.support;

import com.coworkhub.business.dto.ConsumoResponse;
import com.coworkhub.business.dto.EquipamientoResponse;
import com.coworkhub.business.dto.MiembroResponse;
import com.coworkhub.business.dto.PlanResponse;
import com.coworkhub.business.dto.ReservaItemResponse;
import com.coworkhub.business.dto.ReservaResponse;
import com.coworkhub.business.dto.SalaResponse;
import com.coworkhub.business.dto.SedeResponse;
import com.coworkhub.business.dto.ServicioResponse;
import com.coworkhub.persistence.entity.AdditionalService;
import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.Equipment;
import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.Room;

import java.math.BigDecimal;
import java.util.List;

public final class Mappers {

    private Mappers() {
    }

    public static SedeResponse sede(Location location) {
        return new SedeResponse(
                location.getId(),
                location.getName(),
                location.getCity(),
                location.getAddress(),
                location.getOpeningTime(),
                location.getClosingTime()
        );
    }

    public static EquipamientoResponse equipamiento(Equipment equipment) {
        return new EquipamientoResponse(equipment.getId(), equipment.getName());
    }

    public static ServicioResponse servicio(AdditionalService service) {
        return new ServicioResponse(service.getId(), service.getName(), service.getUnitPrice());
    }

    public static PlanResponse plan(MembershipPlan plan) {
        return new PlanResponse(
                plan.getId(),
                plan.getName(),
                plan.getIncludedHoursPerMonth(),
                plan.getOverageDiscount(),
                plan.getMaxActiveBookings()
        );
    }

    public static SalaResponse sala(Room room) {
        List<EquipamientoResponse> equipment = room.getEquipment().stream()
                .map(Mappers::equipamiento)
                .toList();
        return new SalaResponse(
                room.getId(),
                room.getName(),
                room.getType(),
                room.getCapacity(),
                room.getHourlyRate(),
                room.isActive(),
                room.getLocation().getId(),
                room.getLocation().getName(),
                equipment
        );
    }

    public static MiembroResponse miembro(Member member) {
        String username = member.getUserAccount() == null ? null : member.getUserAccount().getUsername();
        return new MiembroResponse(
                member.getId(),
                member.getDocumentNumber(),
                member.getFullName(),
                member.getEmail(),
                member.getStatus(),
                member.getPlan().getId(),
                member.getPlan().getName(),
                username
        );
    }

    public static ReservaResponse reserva(Booking booking) {
        return new ReservaResponse(
                booking.getId(),
                booking.getRoom().getId(),
                booking.getRoom().getName(),
                booking.getMember().getId(),
                booking.getMember().getFullName(),
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getAttendees(),
                booking.getStatus(),
                booking.getRoomCost(),
                booking.getServicesCost(),
                booking.getTotalCost(),
                booking.getCancellationFee(),
                booking.getItems().stream()
                        .map(item -> new ReservaItemResponse(
                                item.getService().getId(),
                                item.getService().getName(),
                                item.getQuantity(),
                                item.getAppliedUnitPrice()
                        ))
                        .toList()
        );
    }

    public static ConsumoResponse consumo(Long miembroId, String mes, BigDecimal incluidas, BigDecimal usadas) {
        BigDecimal restantes = incluidas.subtract(usadas).max(BigDecimal.ZERO);
        BigDecimal excedentes = usadas.subtract(incluidas).max(BigDecimal.ZERO);
        return new ConsumoResponse(miembroId, mes, incluidas, usadas, restantes, excedentes);
    }
}

package com.coworkhub.business.support;

import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;
import com.coworkhub.persistence.entity.Room;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Component
public class BookingPolicy {

    private final Clock clock;

    public BookingPolicy(@Qualifier("businessClock") Clock clock) {
        this.clock = clock;
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    public void validateDuration(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new BusinessRuleException("RN-02", "La hora de fin debe ser posterior a la de inicio");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new BusinessRuleException("RN-02", "La reserva debe comenzar y terminar el mismo día");
        }
        if (!isHalfHour(start) || !isHalfHour(end)) {
            throw new BusinessRuleException("RN-02", "El horario debe comenzar y terminar en punto o a la media hora");
        }
        long minutes = Duration.between(start, end).toMinutes();
        if (minutes < 30 || minutes > 480 || minutes % 30 != 0) {
            throw new BusinessRuleException("RN-02", "La duración debe ser de 30 minutos a 8 horas, en múltiplos de 30 minutos");
        }
    }

    public void validateSchedule(LocalDateTime start, LocalDateTime end, Location location) {
        LocalDateTime now = now();
        if (!start.isAfter(now) || Duration.between(now, start).toMinutes() < 60) {
            throw new BusinessRuleException("RN-03", "La reserva debe ser futura y con al menos 1 hora de anticipación");
        }
        LocalTime opening = location.getOpeningTime();
        LocalTime closing = location.getClosingTime();
        if (start.toLocalTime().isBefore(opening) || end.toLocalTime().isAfter(closing)) {
            throw new BusinessRuleException("RN-03", "El horario está fuera del horario de la sede");
        }
    }

    public void validateRoom(Room room, int attendees) {
        if (!room.isActive()) {
            throw new BusinessRuleException("RN-04", "La sala no está activa");
        }
        if (attendees > room.getCapacity()) {
            throw new BusinessRuleException("RN-04", "Los asistentes superan la capacidad de la sala");
        }
    }

    public void validateMember(Member member) {
        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessRuleException("RN-05", "Un miembro suspendido no puede reservar");
        }
    }

    public void validateActiveBookings(long activeFuture, int maxAllowed) {
        if (activeFuture >= maxAllowed) {
            throw new BusinessRuleException("RN-06", "El miembro alcanzó el máximo de reservas activas de su plan");
        }
    }

    public BigDecimal cancellationFee(Booking booking) {
        if (!booking.getStatus().canTransitionTo(BookingStatus.CANCELLED)) {
            throw new BusinessRuleException("RN-09", "No se puede cancelar una reserva en estado " + booking.getStatus());
        }
        LocalDateTime now = now();
        if (!booking.getStartTime().isAfter(now) || Duration.between(now, booking.getStartTime()).toMinutes() < 120) {
            throw new BusinessRuleException("RN-08", "No se puede cancelar con menos de 2 horas de anticipación");
        }
        if (Duration.between(now, booking.getStartTime()).toHours() >= 24) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return booking.getRoomCost().multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
    }

    public void validateServicesEditable(Booking booking) {
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessRuleException("RN-10", "Los servicios solo se pueden modificar en una reserva pendiente");
        }
    }

    public void validateTransition(Booking booking, BookingStatus target) {
        if (!booking.getStatus().canTransitionTo(target)) {
            throw new BusinessRuleException("RN-09", "No se puede pasar de " + booking.getStatus() + " a " + target);
        }
    }

    private static boolean isHalfHour(LocalDateTime time) {
        int minute = time.getMinute();
        return (minute == 0 || minute == 30) && time.getSecond() == 0 && time.getNano() == 0;
    }
}

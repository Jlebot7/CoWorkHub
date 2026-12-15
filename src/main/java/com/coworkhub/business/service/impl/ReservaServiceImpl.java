package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.ReservaRequest;
import com.coworkhub.business.dto.ReservaResponse;
import com.coworkhub.business.dto.ServicioItemRequest;
import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.ForbiddenException;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.service.ReservaService;
import com.coworkhub.business.support.BookingCostCalculator;
import com.coworkhub.business.support.BookingPolicy;
import com.coworkhub.business.support.Mappers;
import com.coworkhub.business.support.MonthlyUsageCalculator;
import com.coworkhub.business.support.TimeAmounts;
import com.coworkhub.persistence.entity.AdditionalService;
import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingItem;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.Role;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.repository.AdditionalServiceRepository;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import com.coworkhub.security.CurrentUser;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import jakarta.persistence.PessimisticLockException;

@Service
@Transactional
public class ReservaServiceImpl implements ReservaService {

    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final MemberRepository members;
    private final AdditionalServiceRepository services;
    private final BookingPolicy policy;
    private final BookingCostCalculator costCalculator;
    private final MonthlyUsageCalculator usageCalculator;
    private final CurrentUser currentUser;

    public ReservaServiceImpl(
            BookingRepository bookings,
            RoomRepository rooms,
            MemberRepository members,
            AdditionalServiceRepository services,
            BookingPolicy policy,
            BookingCostCalculator costCalculator,
            MonthlyUsageCalculator usageCalculator,
            CurrentUser currentUser
    ) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.members = members;
        this.services = services;
        this.policy = policy;
        this.costCalculator = costCalculator;
        this.usageCalculator = usageCalculator;
        this.currentUser = currentUser;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReservaResponse crear(ReservaRequest request) {
        Long memberId = resolveMemberId(request.miembroId());
        Member member = members.findById(memberId)
                .orElseThrow(() -> new NotFoundException("No existe el miembro " + memberId));
        Room room;
        try {
            room = rooms.findByIdForUpdate(request.salaId())
                    .orElseThrow(() -> new NotFoundException("No existe la sala " + request.salaId()));
        } catch (PessimisticLockException | PessimisticLockingFailureException ex) {
            throw new BusinessRuleException("RN-01", "La sala ya está reservada en ese horario");
        }

        policy.validateDuration(request.inicio(), request.fin());
        policy.validateSchedule(request.inicio(), request.fin(), room.getLocation());
        policy.validateRoom(room, request.asistentes());
        policy.validateMember(member);

        long activeFuture = bookings.countByMember_IdAndStatusInAndStartTimeAfter(
                member.getId(),
                List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED),
                policy.now()
        );
        policy.validateActiveBookings(activeFuture, member.getPlan().getMaxActiveBookings());

        if (bookings.existsOverlap(
                room.getId(),
                request.inicio(),
                request.fin(),
                List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED)
        )) {
            throw new BusinessRuleException("RN-01", "La sala ya está reservada en ese horario");
        }

        YearMonth month = YearMonth.from(request.inicio());
        BigDecimal used = usageCalculator.usedHours(bookings.findByMemberAndStartBetween(
                member.getId(),
                month.atDay(1).atStartOfDay(),
                month.plusMonths(1).atDay(1).atStartOfDay()
        ));
        BigDecimal newHours = TimeAmounts.hoursBetween(request.inicio(), request.fin());

        Booking booking = new Booking();
        booking.setRoom(room);
        booking.setMember(member);
        booking.setStartTime(request.inicio());
        booking.setEndTime(request.fin());
        booking.setAttendees(request.asistentes());
        booking.setStatus(BookingStatus.PENDING);
        booking.setRoomCost(costCalculator.roomCost(room, member.getPlan(), used, newHours));
        booking.setCancellationFee(BigDecimal.ZERO);
        if (request.servicios() != null) {
            for (ServicioItemRequest item : request.servicios()) {
                addOrIncrease(booking, item);
            }
        }
        booking.recalculateTotals();
        return Mappers.reserva(bookings.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public ReservaResponse obtener(Long id) {
        Booking booking = findDetailed(id);
        assertCanView(booking);
        return Mappers.reserva(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservaResponse> listar(Long miembroId, Long salaId, LocalDate fecha, BookingStatus estado) {
        if (salaId != null || fecha != null || estado != null) {
            requireStaff();
        }
        if ((salaId != null) != (fecha != null)) {
            throw new IllegalArgumentException("Debe indicar salaId y fecha conjuntamente");
        }
        List<Booking> result;
        if (miembroId != null) {
            assertCanViewMember(miembroId);
            result = bookings.findByMember_IdOrderByStartTimeDesc(miembroId);
        } else if (salaId != null) {
            LocalDateTime from = fecha.atStartOfDay();
            result = bookings.findByRoom_IdAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTime(
                    salaId, from, from.plusDays(1));
        } else if (estado != null) {
            result = bookings.findByStatusOrderByStartTimeDesc(estado);
        } else if (currentUser.role() == Role.MEMBER) {
            Long mine = currentUser.memberId();
            if (mine == null) {
                return List.of();
            }
            result = bookings.findByMember_IdOrderByStartTimeDesc(mine);
        } else {
            requireStaff();
            result = bookings.findAllByOrderByStartTimeDesc();
        }
        return result.stream().map(Mappers::reserva).toList();
    }

    @Override
    public ReservaResponse agregarServicio(Long id, ServicioItemRequest request) {
        Booking booking = findDetailed(id);
        assertCanManage(booking);
        policy.validateServicesEditable(booking);
        addOrIncrease(booking, request);
        booking.recalculateTotals();
        return Mappers.reserva(booking);
    }

    @Override
    public ReservaResponse quitarServicio(Long id, Long servicioId) {
        Booking booking = findDetailed(id);
        assertCanManage(booking);
        policy.validateServicesEditable(booking);
        BookingItem found = booking.getItems().stream()
                .filter(item -> item.getService().getId().equals(servicioId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("La reserva no incluye el servicio " + servicioId));
        booking.getItems().remove(found);
        booking.recalculateTotals();
        return Mappers.reserva(booking);
    }

    @Override
    public ReservaResponse confirmar(Long id) {
        Booking booking = findDetailed(id);
        policy.validateTransition(booking, BookingStatus.CONFIRMED);
        booking.setStatus(BookingStatus.CONFIRMED);
        return Mappers.reserva(booking);
    }

    @Override
    public ReservaResponse cancelar(Long id) {
        Booking booking = findDetailed(id);
        assertCanManage(booking);
        booking.setCancellationFee(policy.cancellationFee(booking));
        booking.setStatus(BookingStatus.CANCELLED);
        return Mappers.reserva(booking);
    }

    @Override
    public ReservaResponse completar(Long id) {
        Booking booking = findDetailed(id);
        policy.validateTransition(booking, BookingStatus.COMPLETED);
        booking.setStatus(BookingStatus.COMPLETED);
        return Mappers.reserva(booking);
    }

    private void addOrIncrease(Booking booking, ServicioItemRequest request) {
        AdditionalService service = services.findById(request.servicioId())
                .orElseThrow(() -> new NotFoundException("No existe el servicio " + request.servicioId()));
        for (BookingItem item : booking.getItems()) {
            if (item.getService().getId().equals(service.getId())) {
                int updatedQuantity;
                try {
                    updatedQuantity = Math.addExact(item.getQuantity(), request.cantidad());
                } catch (ArithmeticException ex) {
                    throw new IllegalArgumentException("La cantidad total del servicio excede el límite permitido");
                }
                if (updatedQuantity > 1_000) {
                    throw new IllegalArgumentException("La cantidad total del servicio excede el límite permitido");
                }
                item.setQuantity(updatedQuantity);
                return;
            }
        }
        BookingItem item = new BookingItem();
        item.setBooking(booking);
        item.setService(service);
        item.setQuantity(request.cantidad());
        item.setAppliedUnitPrice(service.getUnitPrice());
        booking.getItems().add(item);
    }

    private Booking findDetailed(Long id) {
        return bookings.findDetailedById(id).orElseThrow(() -> new NotFoundException("No existe la reserva " + id));
    }

    private Long resolveMemberId(Long requested) {
        if (currentUser.role() == Role.MEMBER) {
            Long mine = currentUser.memberId();
            if (mine == null) {
                throw new ForbiddenException("El usuario no está asociado a un miembro");
            }
            if (requested != null && !requested.equals(mine)) {
                throw new ForbiddenException("Un miembro solo puede reservar a su nombre");
            }
            return mine;
        }
        if (requested == null) {
            throw new BusinessRuleException("RN-05", "Debe indicar el miembro de la reserva");
        }
        return requested;
    }

    private void assertCanView(Booking booking) {
        if (currentUser.role() == Role.MEMBER && !booking.getMember().getId().equals(currentUser.memberId())) {
            throw new ForbiddenException("No puede consultar las reservas de otro miembro");
        }
    }

    private void assertCanViewMember(Long memberId) {
        if (currentUser.role() == Role.MEMBER && !memberId.equals(currentUser.memberId())) {
            throw new ForbiddenException("No puede consultar las reservas de otro miembro");
        }
    }

    private void assertCanManage(Booking booking) {
        if (currentUser.role() == Role.MEMBER && !booking.getMember().getId().equals(currentUser.memberId())) {
            throw new ForbiddenException("No puede modificar las reservas de otro miembro");
        }
    }

    private void requireStaff() {
        Role role = currentUser.role();
        if (role != Role.ADMIN && role != Role.RECEPTIONIST) {
            throw new ForbiddenException("No tiene permiso para ese filtro de reservas");
        }
    }
}

package com.coworkhub.business;

import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.support.BookingPolicy;
import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;
import com.coworkhub.persistence.entity.Room;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingPolicyTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private BookingPolicy policy;
    private Location location;
    private Room room;

    @BeforeEach
    void setUp() {
        ZonedDateTime fixedNow = ZonedDateTime.of(2030, 6, 3, 8, 0, 0, 0, BOGOTA);
        policy = new BookingPolicy(Clock.fixed(fixedNow.toInstant(), BOGOTA));

        location = new Location();
        location.setOpeningTime(LocalTime.of(7, 0));
        location.setClosingTime(LocalTime.of(21, 0));

        room = new Room();
        room.setActive(true);
        room.setCapacity(6);
        room.setLocation(location);
    }

    @Test
    void rn02RejectsInvalidDurationsAndMinutes() {
        assertThatThrownBy(() -> policy.validateDuration(
                LocalDateTime.of(2030, 6, 4, 10, 0),
                LocalDateTime.of(2030, 6, 4, 10, 0)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-02");

        assertThatThrownBy(() -> policy.validateDuration(
                LocalDateTime.of(2030, 6, 4, 10, 15),
                LocalDateTime.of(2030, 6, 4, 11, 15)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-02");

        assertThatThrownBy(() -> policy.validateDuration(
                LocalDateTime.of(2030, 6, 4, 20, 0),
                LocalDateTime.of(2030, 6, 5, 1, 0)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-02");

        assertThatThrownBy(() -> policy.validateDuration(
                LocalDateTime.of(2030, 6, 4, 8, 0),
                LocalDateTime.of(2030, 6, 4, 16, 30)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-02");

        policy.validateDuration(
                LocalDateTime.of(2030, 6, 4, 8, 30),
                LocalDateTime.of(2030, 6, 4, 16, 30));
    }

    @Test
    void rn03RejectsShortNoticeAndOutsideLocationHours() {
        assertThatThrownBy(() -> policy.validateSchedule(
                LocalDateTime.of(2030, 6, 3, 8, 30),
                LocalDateTime.of(2030, 6, 3, 9, 30),
                location))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-03");

        assertThatThrownBy(() -> policy.validateSchedule(
                LocalDateTime.of(2030, 6, 4, 6, 30),
                LocalDateTime.of(2030, 6, 4, 8, 0),
                location))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-03");

        policy.validateSchedule(
                LocalDateTime.of(2030, 6, 3, 9, 0),
                LocalDateTime.of(2030, 6, 3, 11, 0),
                location);
    }

    @Test
    void rn04AndRn05AndRn06ValidateRoomMemberAndMaxActive() {
        room.setActive(false);
        assertThatThrownBy(() -> policy.validateRoom(room, 2))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-04");

        room.setActive(true);
        assertThatThrownBy(() -> policy.validateRoom(room, 7))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-04");

        Member suspended = new Member();
        suspended.setStatus(MemberStatus.SUSPENDED);
        assertThatThrownBy(() -> policy.validateMember(suspended))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-05");

        assertThatThrownBy(() -> policy.validateActiveBookings(2, 2))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-06");
    }

    @Test
    void rn08CancellationFeesFollow24hAnd2hRules() {
        Booking b = new Booking();
        b.setStatus(BookingStatus.CONFIRMED);
        b.setRoomCost(new BigDecimal("100.00"));

        b.setStartTime(LocalDateTime.of(2030, 6, 4, 8, 0));
        assertThat(policy.cancellationFee(b)).isEqualByComparingTo("0.00");

        b.setStartTime(LocalDateTime.of(2030, 6, 3, 14, 0));
        assertThat(policy.cancellationFee(b)).isEqualByComparingTo("50.00");

        b.setStartTime(LocalDateTime.of(2030, 6, 3, 9, 30));
        assertThatThrownBy(() -> policy.cancellationFee(b))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-08");
    }

    @Test
    void rn09AndRn10ValidateTransitionsAndServiceEditing() {
        Booking b = new Booking();
        b.setStatus(BookingStatus.COMPLETED);
        assertThatThrownBy(() -> policy.validateTransition(b, BookingStatus.CANCELLED))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-09");

        b.setStatus(BookingStatus.CONFIRMED);
        assertThatThrownBy(() -> policy.validateServicesEditable(b))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("codigo").isEqualTo("RN-10");
    }
}

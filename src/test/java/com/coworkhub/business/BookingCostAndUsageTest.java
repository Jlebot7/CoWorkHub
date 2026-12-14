package com.coworkhub.business;

import com.coworkhub.business.support.BookingCostCalculator;
import com.coworkhub.business.support.MonthlyUsageCalculator;
import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.Room;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BookingCostAndUsageTest {

    private final BookingCostCalculator costCalculator = new BookingCostCalculator();
    private final MonthlyUsageCalculator usageCalculator = new MonthlyUsageCalculator();

    @Test
    void rn07CalculatesFreePartialAndDiscountedOverageCosts() {
        Room room = new Room();
        room.setHourlyRate(new BigDecimal("50.00"));

        MembershipPlan plan = new MembershipPlan();
        plan.setIncludedHoursPerMonth(10);
        plan.setOverageDiscount(new BigDecimal("0.20"));

        assertThat(costCalculator.roomCost(room, plan, new BigDecimal("6.00"), new BigDecimal("4.00")))
                .isEqualByComparingTo("0.00");

        // 8h already used -> 2h free + 2h billable at 50 * 0.80 = 80.00
        assertThat(costCalculator.roomCost(room, plan, new BigDecimal("8.00"), new BigDecimal("4.00")))
                .isEqualByComparingTo("80.00");

        // 12h already used -> 3h billable at 50 * 0.80 = 120.00
        assertThat(costCalculator.roomCost(room, plan, new BigDecimal("12.00"), new BigDecimal("3.00")))
                .isEqualByComparingTo("120.00");
    }

    @Test
    void monthlyUsageExcludesFreeCancellationsButCountsPenalizedOnes() {
        Booking completed = booking(BookingStatus.COMPLETED, "0.00", 2);
        Booking freeCancelled = booking(BookingStatus.CANCELLED, "0.00", 3);
        Booking penalizedCancelled = booking(BookingStatus.CANCELLED, "25.00", 1);

        BigDecimal used = usageCalculator.usedHours(List.of(completed, freeCancelled, penalizedCancelled));
        assertThat(used).isEqualByComparingTo("3.00");
    }

    private Booking booking(BookingStatus status, String fee, int hours) {
        Booking b = new Booking();
        b.setStatus(status);
        b.setCancellationFee(new BigDecimal(fee));
        b.setStartTime(LocalDateTime.of(2030, 6, 3, 10, 0));
        b.setEndTime(LocalDateTime.of(2030, 6, 3, 10 + hours, 0));
        return b;
    }
}

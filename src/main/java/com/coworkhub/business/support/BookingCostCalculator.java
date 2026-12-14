package com.coworkhub.business.support;

import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.Room;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class BookingCostCalculator {

    public BigDecimal roomCost(Room room, MembershipPlan plan, BigDecimal hoursAlreadyUsed, BigDecimal newHours) {
        BigDecimal included = BigDecimal.valueOf(plan.getIncludedHoursPerMonth());
        BigDecimal remainingFree = included.subtract(hoursAlreadyUsed).max(BigDecimal.ZERO);
        BigDecimal billable = newHours.subtract(remainingFree).max(BigDecimal.ZERO);
        BigDecimal factor = BigDecimal.ONE.subtract(plan.getOverageDiscount());
        return billable.multiply(room.getHourlyRate()).multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }
}

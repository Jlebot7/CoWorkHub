package com.coworkhub.business.support;

import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
public class MonthlyUsageCalculator {

    public boolean consumesHours(Booking booking) {
        if (booking.getStatus() != BookingStatus.CANCELLED) {
            return true;
        }
        return booking.getCancellationFee() != null && booking.getCancellationFee().compareTo(BigDecimal.ZERO) > 0;
    }

    public BigDecimal usedHours(List<Booking> bookings) {
        return bookings.stream()
                .filter(this::consumesHours)
                .map(b -> TimeAmounts.hoursBetween(b.getStartTime(), b.getEndTime()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }
}

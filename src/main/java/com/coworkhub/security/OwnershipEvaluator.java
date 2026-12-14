package com.coworkhub.security;

import com.coworkhub.business.dto.ReservaRequest;
import com.coworkhub.persistence.entity.Role;
import com.coworkhub.persistence.repository.BookingRepository;
import org.springframework.stereotype.Component;

@Component("ownership")
public class OwnershipEvaluator {

    private final CurrentUser currentUser;
    private final BookingRepository bookings;

    public OwnershipEvaluator(CurrentUser currentUser, BookingRepository bookings) {
        this.currentUser = currentUser;
        this.bookings = bookings;
    }

    public boolean isStaff() {
        Role role = currentUser.role();
        return role == Role.ADMIN || role == Role.RECEPTIONIST;
    }

    public boolean canAccessMember(Long memberId) {
        if (isStaff()) {
            return true;
        }
        return memberId != null && memberId.equals(currentUser.memberId());
    }

    public boolean canBookFor(ReservaRequest request) {
        if (isStaff()) {
            return true;
        }
        Long mine = currentUser.memberId();
        if (mine == null) {
            return false;
        }
        return request.miembroId() == null || mine.equals(request.miembroId());
    }

    public boolean canAccessBooking(Long bookingId) {
        if (isStaff()) {
            return true;
        }
        Long mine = currentUser.memberId();
        if (mine == null) {
            return false;
        }
        return bookings.findById(bookingId)
                .map(booking -> booking.getMember().getId().equals(mine))
                .orElse(true);
    }
}

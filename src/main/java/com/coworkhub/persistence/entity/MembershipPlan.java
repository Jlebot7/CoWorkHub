package com.coworkhub.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "membership_plans")
public class MembershipPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String name;

    @Column(name = "included_hours_per_month", nullable = false)
    private Integer includedHoursPerMonth;

    @Column(name = "overage_discount", nullable = false, precision = 5, scale = 2)
    private BigDecimal overageDiscount;

    @Column(name = "max_active_bookings", nullable = false)
    private Integer maxActiveBookings;

    @OneToMany(mappedBy = "plan")
    private List<Member> members = new ArrayList<>();
}

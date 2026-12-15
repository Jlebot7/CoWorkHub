package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.ConsumoResponse;
import com.coworkhub.business.dto.MiembroRequest;
import com.coworkhub.business.dto.MiembroResponse;
import com.coworkhub.business.dto.MiembroUpdateRequest;
import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.service.MiembroService;
import com.coworkhub.business.support.BookingPolicy;
import com.coworkhub.business.support.Mappers;
import com.coworkhub.business.support.MonthlyUsageCalculator;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.Role;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.coworkhub.security.CurrentUser;
import com.coworkhub.security.SecurityAuditLogger;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

@Service
@Transactional
public class MiembroServiceImpl implements MiembroService {

    private final MemberRepository members;
    private final MembershipPlanRepository plans;
    private final UserAccountRepository accounts;
    private final BookingRepository bookings;
    private final PasswordEncoder passwordEncoder;
    private final MonthlyUsageCalculator usageCalculator;
    private final BookingPolicy policy;
    private final CurrentUser currentUser;
    private final SecurityAuditLogger auditLogger;

    public MiembroServiceImpl(
            MemberRepository members,
            MembershipPlanRepository plans,
            UserAccountRepository accounts,
            BookingRepository bookings,
            PasswordEncoder passwordEncoder,
            MonthlyUsageCalculator usageCalculator,
            BookingPolicy policy,
            CurrentUser currentUser,
            SecurityAuditLogger auditLogger
    ) {
        this.members = members;
        this.plans = plans;
        this.accounts = accounts;
        this.bookings = bookings;
        this.passwordEncoder = passwordEncoder;
        this.usageCalculator = usageCalculator;
        this.policy = policy;
        this.currentUser = currentUser;
        this.auditLogger = auditLogger;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MiembroResponse> listar(String nombre, MemberStatus estado) {
        List<Member> result;
        boolean hasName = nombre != null && !nombre.isBlank();
        if (hasName && estado != null) {
            result = members.searchByFullNameAndStatus(escapeLikePattern(nombre.trim()), estado);
        } else if (hasName) {
            result = members.searchByFullName(escapeLikePattern(nombre.trim()));
        } else if (estado != null) {
            result = members.findByStatus(estado);
        } else {
            result = members.findAllBy();
        }
        return result.stream().map(Mappers::miembro).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MiembroResponse obtener(Long id) {
        return Mappers.miembro(find(id));
    }

    @Override
    public MiembroResponse crear(MiembroRequest request) {
        String documento = request.documento().trim();
        String email = request.email().trim();
        String usuario = request.usuario().trim();
        String nombre = request.nombre().trim();

        assertDocument(documento, null);
        assertEmail(email, null);
        if (accounts.existsByUsernameIgnoreCase(usuario)) {
            throw new BusinessRuleException("RN-11", "Ya existe un usuario con ese nombre");
        }
        MembershipPlan plan = plans.findById(request.planId())
                .orElseThrow(() -> new NotFoundException("No existe el plan " + request.planId()));

        UserAccount account = new UserAccount();
        account.setUsername(usuario);
        account.setPassword(passwordEncoder.encode(request.contrasena()));
        account.setRole(Role.MEMBER);

        Member member = new Member();
        member.setDocumentNumber(documento);
        member.setFullName(nombre);
        member.setEmail(email);
        member.setStatus(MemberStatus.ACTIVE);
        member.setPlan(plan);
        member.setUserAccount(account);
        Member saved = members.save(member);
        auditLogger.adminAction(currentUser.username(), "MEMBER_CREATED", "memberId=" + saved.getId() + ",user=" + usuario);
        return Mappers.miembro(saved);
    }

    @Override
    public MiembroResponse actualizar(Long id, MiembroUpdateRequest request) {
        Member member = find(id);
        String documento = request.documento().trim();
        String email = request.email().trim();
        String nombre = request.nombre().trim();

        assertDocument(documento, id);
        assertEmail(email, id);
        MembershipPlan plan = plans.findById(request.planId())
                .orElseThrow(() -> new NotFoundException("No existe el plan " + request.planId()));
        member.setDocumentNumber(documento);
        member.setFullName(nombre);
        member.setEmail(email);
        member.setPlan(plan);
        auditLogger.adminAction(currentUser.username(), "MEMBER_UPDATED", "memberId=" + id);
        return Mappers.miembro(member);
    }

    @Override
    public MiembroResponse suspender(Long id) {
        Member member = find(id);
        member.setStatus(MemberStatus.SUSPENDED);
        auditLogger.adminAction(currentUser.username(), "MEMBER_SUSPENDED", "memberId=" + id);
        return Mappers.miembro(member);
    }

    @Override
    public MiembroResponse activar(Long id) {
        Member member = find(id);
        member.setStatus(MemberStatus.ACTIVE);
        auditLogger.adminAction(currentUser.username(), "MEMBER_ACTIVATED", "memberId=" + id);
        return Mappers.miembro(member);
    }

    @Override
    public void eliminar(Long id) {
        Member member = find(id);
        if (bookings.existsByMember_Id(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar un miembro con reservas");
        }
        String username = member.getUserAccount() == null ? "-" : member.getUserAccount().getUsername();
        members.delete(member);
        auditLogger.adminAction(currentUser.username(), "MEMBER_DELETED", "memberId=" + id + ",user=" + username);
    }

    @Override
    @Transactional(readOnly = true)
    public ConsumoResponse consumo(Long id, YearMonth mes) {
        Member member = find(id);
        YearMonth target = mes == null ? YearMonth.from(policy.now()) : mes;
        LocalDateTime from = target.atDay(1).atStartOfDay();
        LocalDateTime to = target.plusMonths(1).atDay(1).atStartOfDay();
        BigDecimal usadas = usageCalculator.usedHours(bookings.findByMemberAndStartBetween(id, from, to));
        return Mappers.consumo(
                id,
                target.toString(),
                BigDecimal.valueOf(member.getPlan().getIncludedHoursPerMonth()),
                usadas
        );
    }

    private Member find(Long id) {
        return members.findById(id).orElseThrow(() -> new NotFoundException("No existe el miembro " + id));
    }

    private void assertDocument(String documento, Long id) {
        boolean exists = id == null
                ? members.existsByDocumentNumber(documento)
                : members.existsByDocumentNumberAndIdNot(documento, id);
        if (exists) {
            throw new BusinessRuleException("RN-11", "Ya existe un miembro con ese documento");
        }
    }

    private void assertEmail(String email, Long id) {
        boolean exists = id == null
                ? members.existsByEmailIgnoreCase(email)
                : members.existsByEmailIgnoreCaseAndIdNot(email, id);
        if (exists) {
            throw new BusinessRuleException("RN-11", "Ya existe un miembro con ese email");
        }
    }

    private static String escapeLikePattern(String value) {
        return value
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }
}

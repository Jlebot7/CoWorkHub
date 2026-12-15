package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.PlanRequest;
import com.coworkhub.business.dto.PlanResponse;
import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.service.PlanService;
import com.coworkhub.business.support.Mappers;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class PlanServiceImpl implements PlanService {

    private final MembershipPlanRepository plans;
    private final MemberRepository members;

    public PlanServiceImpl(MembershipPlanRepository plans, MemberRepository members) {
        this.plans = plans;
        this.members = members;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanResponse> listar() {
        return plans.findAll().stream().map(Mappers::plan).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PlanResponse obtener(Long id) {
        return Mappers.plan(find(id));
    }

    @Override
    public PlanResponse crear(PlanRequest request) {
        assertUnique(request.nombre(), null);
        MembershipPlan plan = new MembershipPlan();
        apply(plan, request);
        return Mappers.plan(plans.save(plan));
    }

    @Override
    public PlanResponse actualizar(Long id, PlanRequest request) {
        MembershipPlan plan = find(id);
        assertUnique(request.nombre(), id);
        apply(plan, request);
        return Mappers.plan(plan);
    }

    @Override
    public void eliminar(Long id) {
        MembershipPlan plan = find(id);
        if (members.existsByPlan_Id(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar un plan con miembros asociados");
        }
        plans.delete(plan);
    }

    private MembershipPlan find(Long id) {
        return plans.findById(id).orElseThrow(() -> new NotFoundException("No existe el plan " + id));
    }

    private void assertUnique(String nombre, Long id) {
        String normalized = nombre.trim();
        boolean exists = id == null
                ? plans.existsByNameIgnoreCase(normalized)
                : plans.existsByNameIgnoreCaseAndIdNot(normalized, id);
        if (exists) {
            throw new BusinessRuleException("RN-11", "Ya existe un plan con ese nombre");
        }
    }

    private void apply(MembershipPlan plan, PlanRequest request) {
        plan.setName(request.nombre().trim());
        plan.setIncludedHoursPerMonth(request.horasIncluidas());
        plan.setOverageDiscount(request.descuentoExcedente());
        plan.setMaxActiveBookings(request.maxReservasActivas());
    }
}

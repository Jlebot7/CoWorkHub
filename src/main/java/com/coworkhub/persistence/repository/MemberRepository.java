package com.coworkhub.persistence.repository;

import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByDocumentNumber(String documentNumber);

    boolean existsByDocumentNumberAndIdNot(String documentNumber, Long id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByPlan_Id(Long planId);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    Optional<Member> findWithPlanById(Long id);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findByFullNameContainingIgnoreCaseAndStatus(String nombre, MemberStatus status);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findByFullNameContainingIgnoreCase(String nombre);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findByStatus(MemberStatus status);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findAllBy();
}

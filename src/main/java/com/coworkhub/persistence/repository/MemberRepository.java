package com.coworkhub.persistence.repository;

import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
    @Query("""
            SELECT m FROM Member m
            WHERE LOWER(m.fullName) LIKE LOWER(CONCAT('%', :pattern, '%')) ESCAPE '!'
              AND m.status = :status
            """)
    List<Member> searchByFullNameAndStatus(@Param("pattern") String pattern, @Param("status") MemberStatus status);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    @Query("""
            SELECT m FROM Member m
            WHERE LOWER(m.fullName) LIKE LOWER(CONCAT('%', :pattern, '%')) ESCAPE '!'
            """)
    List<Member> searchByFullName(@Param("pattern") String pattern);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findByStatus(MemberStatus status);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findAllBy();
}

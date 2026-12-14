package com.coworkhub.persistence.repository;

import com.coworkhub.persistence.entity.Room;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {

    boolean existsByLocation_IdAndNameIgnoreCase(Long locationId, String name);

    boolean existsByLocation_IdAndNameIgnoreCaseAndIdNot(Long locationId, String name, Long id);

    boolean existsByLocation_Id(Long locationId);

    boolean existsByEquipment_Id(Long equipmentId);

    @EntityGraph(attributePaths = {"location", "equipment"})
    List<Room> findByLocation_Id(Long locationId);

    @EntityGraph(attributePaths = {"location", "equipment"})
    List<Room> findAllBy();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT r FROM Room r WHERE r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);
}

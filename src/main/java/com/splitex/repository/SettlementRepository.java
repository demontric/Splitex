package com.splitex.repository;

import com.splitex.entity.Settlement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface SettlementRepository extends JpaRepository<Settlement, UUID> {

    @Query("""
        SELECT s FROM Settlement s
        JOIN FETCH s.fromUser
        JOIN FETCH s.toUser
        WHERE s.trip.id = :tripId
    """)
    List<Settlement> findByTripIdWithUsers(@Param("tripId") UUID tripId);
}
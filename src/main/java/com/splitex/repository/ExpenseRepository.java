package com.splitex.repository;

import com.splitex.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    @Query("SELECT e FROM Expense e JOIN FETCH e.paidBy WHERE e.trip.id = :tripId ORDER BY e.createdAt DESC")
    List<Expense> findByTripIdWithPayer(@Param("tripId") UUID tripId);

    Optional<Expense> findByIdAndTripId(UUID id, UUID tripId);
}
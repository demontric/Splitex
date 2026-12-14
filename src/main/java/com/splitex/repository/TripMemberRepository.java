package com.splitex.repository;

import com.splitex.entity.TripMember;
import com.splitex.entity.TripMemberId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface TripMemberRepository extends JpaRepository<TripMember, TripMemberId> {

    boolean existsByIdTripIdAndIdUserId(UUID tripId, UUID userId);

    @Query("SELECT tm FROM TripMember tm JOIN FETCH tm.user WHERE tm.id.tripId = :tripId")
    List<TripMember> findMembersWithUserByTripId(@Param("tripId") UUID tripId);

    @Query("SELECT tm FROM TripMember tm JOIN FETCH tm.trip WHERE tm.id.userId = :userId ORDER BY tm.joinedAt DESC")
    List<TripMember> findTripsByUserId(@Param("userId") UUID userId);
}
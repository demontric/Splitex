package com.splitex.controller;
import com.splitex.dto.*;
import com.splitex.service.SettlementService;
import com.splitex.service.TripService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
public class TripController {

    private final TripService tripService;
    private final SettlementService settlementService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripDetailResponse createTrip(
            @Valid @RequestBody CreateTripRequest request,
            @RequestHeader("X-User-Id") UUID currentUserId
    ) {
        return tripService.createTrip(request.name(), currentUserId);
    }

    @PostMapping("/join")
    public TripDetailResponse joinTrip(
            @Valid @RequestBody JoinTripRequest request,
            @RequestHeader("X-User-Id") UUID currentUserId
    ) {
        return tripService.joinTrip(request.inviteCode(), currentUserId);
    }

    @GetMapping("/{tripId}")
    public TripDetailResponse getTrip(
            @PathVariable UUID tripId,
            @RequestHeader("X-User-Id") UUID currentUserId
    ) {
        return tripService.getTripDetail(tripId, currentUserId);
    }

    @PostMapping("/{tripId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseDto addExpense(
            @PathVariable UUID tripId,
            @Valid @RequestBody CreateExpenseRequest request,
            @RequestHeader("X-User-Id") UUID currentUserId
    ) {
        return tripService.addExpense(tripId, request, currentUserId);
    }

    @DeleteMapping("/{tripId}/expenses/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteExpense(
            @PathVariable UUID tripId,
            @PathVariable UUID expenseId,
            @RequestHeader("X-User-Id") UUID currentUserId
    ) {
        tripService.deleteExpense(tripId, expenseId, currentUserId);
    }

    @PostMapping("/{tripId}/end")
    public List<SettlementDto> endTrip(
            @PathVariable UUID tripId,
            @RequestHeader("X-User-Id") UUID currentUserId
    ) {
        return settlementService.endTripAndSettle(tripId, currentUserId);
    }
}
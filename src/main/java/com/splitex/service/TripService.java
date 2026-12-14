package com.splitex.service;

import com.splitex.dto.*;
import com.splitex.entity.*;
import com.splitex.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TripService {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final ExpenseRepository expenseRepository;
    private final SettlementRepository settlementRepository;

    @Transactional
    public TripDetailResponse createTrip(String name, UUID currentUserId) {
        User creator = getUserOrThrow(currentUserId);

        Trip trip = tripRepository.save(Trip.builder()
                .name(name.trim())
                .inviteCode(generateUniqueInviteCode())
                .createdBy(creator)
                .build());

        tripMemberRepository.save(TripMember.builder()
                .id(new TripMemberId(trip.getId(), creator.getId()))
                .trip(trip)
                .user(creator)
                .build());

        return getTripDetail(trip.getId(), currentUserId);
    }

    @Transactional
    public TripDetailResponse joinTrip(String inviteCode, UUID currentUserId) {
        User user = getUserOrThrow(currentUserId);
        Trip trip = tripRepository.findByInviteCode(inviteCode.trim().toUpperCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid invite code"));

        if (trip.getStatus() != TripStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This trip has already ended");
        }

        if (!tripMemberRepository.existsByIdTripIdAndIdUserId(trip.getId(), user.getId())) {
            tripMemberRepository.save(TripMember.builder()
                    .id(new TripMemberId(trip.getId(), user.getId()))
                    .trip(trip)
                    .user(user)
                    .build());
        }

        return getTripDetail(trip.getId(), currentUserId);
    }

    @Transactional(readOnly = true)
    public TripDetailResponse getTripDetail(UUID tripId, UUID currentUserId) {
        Trip trip = getTripOrThrow(tripId);
        requireMember(tripId, currentUserId);

        List<UserSummaryDto> members = tripMemberRepository.findMembersWithUserByTripId(tripId)
                .stream()
                .map(tm -> new UserSummaryDto(
                        tm.getUser().getId(),
                        tm.getUser().getName(),
                        tm.getUser().getUpiQrUrl()
                ))
                .toList();

        List<Expense> expenseEntities = expenseRepository.findByTripIdWithPayer(tripId);
        long totalPaise = expenseEntities.stream().mapToLong(Expense::getAmountPaise).sum();

        List<ExpenseDto> expenses = expenseEntities.stream()
                .map(e -> new ExpenseDto(
                        e.getId(),
                        e.getPaidBy().getId(),
                        e.getPaidBy().getName(),
                        e.getAmountPaise(),
                        e.getDescription(),
                        e.getScreenshotUrl(),
                        e.getCreatedAt()
                ))
                .toList();

        List<SettlementDto> settlements = settlementRepository.findByTripIdWithUsers(tripId)
                .stream()
                .map(s -> new SettlementDto(
                        s.getId(),
                        s.getFromUser().getId(),
                        s.getFromUser().getName(),
                        s.getToUser().getId(),
                        s.getToUser().getName(),
                        s.getToUser().getUpiQrUrl(),
                        s.getAmountPaise(),
                        s.isPaid(),
                        s.getPaidAt()
                ))
                .toList();

        return new TripDetailResponse(
                trip.getId(),
                trip.getName(),
                trip.getInviteCode(),
                trip.getStatus(),
                trip.getCreatedBy().getId(),
                totalPaise,
                members,
                expenses,
                settlements
        );
    }

    @Transactional
    public ExpenseDto addExpense(UUID tripId, CreateExpenseRequest req, UUID currentUserId) {
        Trip trip = getTripOrThrow(tripId);
        requireMember(tripId, currentUserId);

        if (trip.getStatus() != TripStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot add expenses after trip has ended");
        }

        User payer = getUserOrThrow(currentUserId);
        Expense saved = expenseRepository.save(Expense.builder()
                .trip(trip)
                .paidBy(payer)
                .amountPaise(req.amountPaise())
                .description(req.description().trim())
                .screenshotUrl(req.screenshotUrl().trim())
                .build());

        return new ExpenseDto(
                saved.getId(),
                payer.getId(),
                payer.getName(),
                saved.getAmountPaise(),
                saved.getDescription(),
                saved.getScreenshotUrl(),
                saved.getCreatedAt()
        );
    }

    @Transactional
    public void deleteExpense(UUID tripId, UUID expenseId, UUID currentUserId) {
        Trip trip = getTripOrThrow(tripId);
        requireMember(tripId, currentUserId);

        if (trip.getStatus() != TripStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete expenses after trip has ended");
        }

        Expense expense = expenseRepository.findByIdAndTripId(expenseId, tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));

        boolean isOwnerOrCreator = expense.getPaidBy().getId().equals(currentUserId)
                || trip.getCreatedBy().getId().equals(currentUserId);

        if (!isOwnerOrCreator) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the payer or trip creator can delete this expense");
        }

        expenseRepository.delete(expense);
    }

    private User getUserOrThrow(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Trip getTripOrThrow(UUID tripId) {
        return tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));
    }

    private void requireMember(UUID tripId, UUID userId) {
        if (!tripMemberRepository.existsByIdTripIdAndIdUserId(tripId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this trip");
        }
    }

    private String generateUniqueInviteCode() {
        String code;
        do {
            StringBuilder sb = new StringBuilder("SPX-");
            for (int i = 0; i < 4; i++) {
                sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            }
            code = sb.toString();
        } while (tripRepository.existsByInviteCode(code));
        return code;
    }
}
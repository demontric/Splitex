package com.splitex.service;

import com.splitex.dto.SettlementDto;
import com.splitex.entity.*;
import com.splitex.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SettlementService {

    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final ExpenseRepository expenseRepository;
    private final SettlementRepository settlementRepository;

    @Transactional
    public List<SettlementDto> endTripAndSettle(UUID tripId, UUID currentUserId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));

        if (!trip.getCreatedBy().getId().equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the trip creator can end the trip");
        }

        if (trip.getStatus() == TripStatus.ENDED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Trip has already ended");
        }

        List<TripMember> tripMembers = tripMemberRepository.findMembersWithUserByTripId(tripId);
        if (tripMembers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trip has no members");
        }

        List<Expense> expenses = expenseRepository.findByTripIdWithPayer(tripId);

        // 1. Sum what each member paid and the overall trip total (in paise)
        Map<UUID, Long> paidByUser = new HashMap<>();
        List<User> members = new ArrayList<>();
        for (TripMember tm : tripMembers) {
            User user = tm.getUser();
            members.add(user);
            paidByUser.put(user.getId(), 0L);
        }

        long totalPaise = 0L;
        for (Expense expense : expenses) {
            UUID payerId = expense.getPaidBy().getId();
            paidByUser.merge(payerId, expense.getAmountPaise(), Long::sum);
            totalPaise += expense.getAmountPaise();
        }

        // 2. Lock the trip
        trip.setStatus(TripStatus.ENDED);
        trip.setEndedAt(Instant.now());
        tripRepository.save(trip);

        if (totalPaise == 0L || members.size() < 2) {
            return List.of();
        }

        // 3. Split equally with exact paise remainder handling
        int n = members.size();
        long baseShare = totalPaise / n;
        long remainder = totalPaise % n;

        // Deterministic order so remainder distribution is reproducible
        members.sort(Comparator.comparing(User::getId));

        List<Balance> payers = new ArrayList<>();
        List<Balance> receivers = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            User member = members.get(i);
            long memberShare = baseShare + (i < remainder ? 1L : 0L);
            long paid = paidByUser.getOrDefault(member.getId(), 0L);
            long net = paid - memberShare;

            if (net < 0) {
                payers.add(new Balance(member, -net));     // Member owes money
            } else if (net > 0) {
                receivers.add(new Balance(member, net));   // Member gets paid
            }
        }

        // Sort largest balances first to keep transfers minimal
        payers.sort((a, b) -> Long.compare(b.amountPaise, a.amountPaise));
        receivers.sort((a, b) -> Long.compare(b.amountPaise, a.amountPaise));

        // 4. Greedy payer-to-receiver matching
        List<Settlement> settlements = new ArrayList<>();
        int p = 0;
        int r = 0;

        while (p < payers.size() && r < receivers.size()) {
            Balance payer = payers.get(p);
            Balance receiver = receivers.get(r);
            long transfer = Math.min(payer.amountPaise, receiver.amountPaise);

            settlements.add(Settlement.builder()
                    .trip(trip)
                    .fromUser(payer.user)
                    .toUser(receiver.user)
                    .amountPaise(transfer)
                    .build());

            payer.amountPaise -= transfer;
            receiver.amountPaise -= transfer;

            if (payer.amountPaise == 0L) p++;
            if (receiver.amountPaise == 0L) r++;
        }

        List<Settlement> saved = settlementRepository.saveAll(settlements);
        return saved.stream().map(this::toDto).toList();
    }

    @Transactional
    public SettlementDto markAsPaid(UUID settlementId, UUID currentUserId) {
        Settlement settlement = settlementRepository.findById(settlementId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Settlement not found"));

        boolean isParticipant = settlement.getFromUser().getId().equals(currentUserId)
                || settlement.getToUser().getId().equals(currentUserId);

        if (!isParticipant) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the payer or receiver can mark this paid");
        }

        if (!settlement.isPaid()) {
            settlement.setPaid(true);
            settlement.setPaidAt(Instant.now());
            settlementRepository.save(settlement);
        }

        return toDto(settlement);
    }

    private SettlementDto toDto(Settlement s) {
        return new SettlementDto(
                s.getId(),
                s.getFromUser().getId(),
                s.getFromUser().getName(),
                s.getToUser().getId(),
                s.getToUser().getName(),
                s.getToUser().getUpiQrUrl(),
                s.getAmountPaise(),
                s.isPaid(),
                s.getPaidAt()
        );
    }

    private static class Balance {
        final User user;
        long amountPaise;

        Balance(User user, long amountPaise) {
            this.user = user;
            this.amountPaise = amountPaise;
        }
    }
}
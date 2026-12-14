package com.splitex.dto;

import com.splitex.entity.TripStatus;
import java.util.List;
import java.util.UUID;

public record TripDetailResponse(
        UUID id,
        String name,
        String inviteCode,
        TripStatus status,
        UUID createdById,
        long totalPaise,
        List<UserSummaryDto> members,
        List<ExpenseDto> expenses,
        List<SettlementDto> settlements
) {}
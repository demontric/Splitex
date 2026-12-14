package com.splitex.dto;

import java.time.Instant;
import java.util.UUID;

public record SettlementDto(
        UUID id,
        UUID fromUserId,
        String fromUserName,
        UUID toUserId,
        String toUserName,
        String toUserUpiQrUrl,   // Shown directly to the payer
        long amountPaise,
        boolean paid,
        Instant paidAt
) {}
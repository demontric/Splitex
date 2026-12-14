package com.splitex.dto;

import java.time.Instant;
import java.util.UUID;

public record ExpenseDto(
        UUID id,
        UUID paidById,
        String paidByName,
        long amountPaise,
        String description,
        String screenshotUrl,
        Instant createdAt
) {}
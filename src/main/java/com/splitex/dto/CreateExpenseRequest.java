package com.splitex.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record CreateExpenseRequest(
        @Positive(message = "Amount must be greater than zero")
        long amountPaise,

        @NotBlank(message = "Description is required")
        String description,

        @NotBlank(message = "Screenshot URL is required")
        String screenshotUrl
) {}
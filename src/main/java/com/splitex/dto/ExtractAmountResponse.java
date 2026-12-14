package com.splitex.dto;

public record ExtractAmountResponse(
        long amountPaise,
        String screenshotUrl
) {}
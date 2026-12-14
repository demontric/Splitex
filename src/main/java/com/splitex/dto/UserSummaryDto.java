package com.splitex.dto;

import java.util.UUID;

public record UserSummaryDto(
        UUID id,
        String name,
        String upiQrUrl
) {}
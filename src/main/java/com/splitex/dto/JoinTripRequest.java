package com.splitex.dto;

import jakarta.validation.constraints.NotBlank;

public record JoinTripRequest(
        @NotBlank(message = "Invite code is required")
        String inviteCode
) {}
package com.splitex.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateTripRequest(
        @NotBlank(message = "Trip name is required")
        String name
) {}
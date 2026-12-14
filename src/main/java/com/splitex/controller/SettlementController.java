package com.splitex.controller;

import com.splitex.dto.SettlementDto;
import com.splitex.service.SettlementService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/settlements")
@RequiredArgsConstructor
public class SettlementController {

    private final SettlementService settlementService;

    @PatchMapping("/{settlementId}/paid")
    public SettlementDto markPaid(
            @PathVariable UUID settlementId,
            @RequestHeader("X-User-Id") UUID currentUserId
    ) {
        return settlementService.markAsPaid(settlementId, currentUserId);
    }
}
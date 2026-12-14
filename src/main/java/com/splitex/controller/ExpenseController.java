package com.splitex.controller;

import com.splitex.dto.ExtractAmountResponse;
import com.splitex.service.ExpenseExtractorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/expenses")
@RequiredArgsConstructor
public class ExpenseController {

    private final ExpenseExtractorService expenseExtractorService;

    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ExtractAmountResponse extractAmount(@RequestParam("file") MultipartFile file) {
        return expenseExtractorService.extractAndSave(file);
    }
}

package com.splitex.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.*;
import com.splitex.dto.ExtractAmountResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Service
public class ExpenseExtractorService {

    private static final String GEMINI_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent";

    private static final String PROMPT = """
        Look at this Indian UPI payment screenshot (GPay, PhonePe, Paytm, BHIM, or bank app).
        Extract ONLY the main paid amount in INR. Ignore dates, times, UTR numbers, phone numbers, and account balances.
        Return ONLY valid JSON in this exact format: {"amount_rupees": 450.00}
        If no paid amount is clearly visible, return: {"amount_rupees": null}
        """;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final FileStorageService fileStorageService;
    private final String apiKey;

    public ExpenseExtractorService(
            ObjectMapper objectMapper,
            FileStorageService fileStorageService,
            @Value("${splitex.gemini.api-key}") String apiKey
    ) {
        this.restClient = RestClient.create();
        this.objectMapper = objectMapper;
        this.fileStorageService = fileStorageService;
        this.apiKey = apiKey;
    }

    public ExtractAmountResponse extractAndSave(MultipartFile screenshot) {
        // 1. Validate and save the screenshot first
        String screenshotUrl = fileStorageService.saveImage(screenshot, "receipts");

        // 2. Encode image as Base64 for Gemini Vision
        String base64Image;
        try {
            base64Image = Base64.getEncoder().encodeToString(screenshot.getBytes());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read screenshot bytes");
        }

        String mimeType = screenshot.getContentType() != null ? screenshot.getContentType() : "image/jpeg";

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(
                                Map.of("text", PROMPT),
                                Map.of("inline_data", Map.of(
                                        "mime_type", mimeType,
                                        "data", base64Image
                                ))
                        ))
                ),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "temperature", 0.0
                )
        );

        // 3. Call Gemini Vision API
        String rawResponse = restClient.post()
                .uri(GEMINI_URL)
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String.class);

        long amountPaise = parseAmountPaise(rawResponse);
        return new ExtractAmountResponse(amountPaise, screenshotUrl);
    }

    private long parseAmountPaise(String rawResponse) {
        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            String jsonText = root.path("candidates").get(0)
                    .path("content").path("parts").get(0)
                    .path("text").asText();

            JsonNode extracted = objectMapper.readTree(jsonText);
            JsonNode amountNode = extracted.path("amount_rupees");

            if (amountNode.isMissingNode() || amountNode.isNull()) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Could not detect a paid amount in this screenshot. Please enter it manually."
                );
            }

            BigDecimal rupees = new BigDecimal(amountNode.asText());
            long paise = rupees.multiply(BigDecimal.valueOf(100))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();

            if (paise <= 0) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Extracted amount must be greater than zero");
            }
            return paise;
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to parse amount from Vision API response");
        }
    }
}
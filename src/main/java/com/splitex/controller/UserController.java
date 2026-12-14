package com.splitex.controller;

import com.splitex.dto.UserSummaryDto;
import com.splitex.entity.User;
import com.splitex.repository.UserRepository;
import com.splitex.service.FileStorageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public record CreateUserRequest(
            @NotBlank String name,
            @NotBlank String email
    ) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummaryDto createUser(@Valid @RequestBody CreateUserRequest request) {
        User user = userRepository.findByEmail(request.email().trim().toLowerCase())
                .orElseGet(() -> userRepository.save(User.builder()
                        .name(request.name().trim())
                        .email(request.email().trim().toLowerCase())
                        .build()));

        return new UserSummaryDto(user.getId(), user.getName(), user.getUpiQrUrl());
    }

    @PutMapping(value = "/me/qr", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserSummaryDto uploadUpiQr(
            @RequestParam("file") MultipartFile file,
            @RequestHeader("X-User-Id") UUID currentUserId
    ) {
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        String qrUrl = fileStorageService.saveImage(file, "qrs");
        user.setUpiQrUrl(qrUrl);
        userRepository.save(user);

        return new UserSummaryDto(user.getId(), user.getName(), user.getUpiQrUrl());
    }
}
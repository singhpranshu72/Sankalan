package com.playground.dto.auth;

import com.playground.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param adminKey required only when {@code role} is ADMIN */
public record SignupRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_.]{3,30}$",
                message = "must be 3-30 letters, digits, '_' or '.'") String username,
        @NotBlank @Email @Size(max = 120) String email,
        @NotBlank @Size(min = 6, max = 100, message = "must be at least 6 characters") String password,
        @NotNull Role role,
        String adminKey) {
}

package com.playground.dto.auth;

import com.playground.model.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * @param login username or email
 * @param role  the login tab used; must match the account's role
 */
public record LoginRequest(
        @NotBlank String login,
        @NotBlank String password,
        @NotNull Role role) {
}

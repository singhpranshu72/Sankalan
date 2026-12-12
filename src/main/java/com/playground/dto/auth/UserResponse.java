package com.playground.dto.auth;

import com.playground.model.Role;
import com.playground.security.AppUserPrincipal;

public record UserResponse(Long id, String fullName, String username, String email, Role role) {

    public static UserResponse from(AppUserPrincipal p) {
        return new UserResponse(p.getId(), p.getFullName(), p.getUsername(), p.getEmail(), p.getRole());
    }
}

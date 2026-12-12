package com.playground.security;

import com.playground.model.Role;
import com.playground.model.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;

/** The logged-in user as stored in the HTTP session. */
public class AppUserPrincipal implements UserDetails, Serializable {

    private final Long id;
    private final String username;
    private final String fullName;
    private final String email;
    private final String passwordHash;
    private final Role role;

    public AppUserPrincipal(User u) {
        this.id = u.getId();
        this.username = u.getUsername();
        this.fullName = u.getFullName();
        this.email = u.getEmail();
        this.passwordHash = u.getPasswordHash();
        this.role = u.getRole();
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public Role getRole() { return role; }
    public boolean isAdmin() { return role == Role.ADMIN; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return username; }
}

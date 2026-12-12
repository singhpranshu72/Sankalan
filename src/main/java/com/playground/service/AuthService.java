package com.playground.service;

import com.playground.config.PlaygroundProperties;
import com.playground.dto.auth.LoginRequest;
import com.playground.dto.auth.SignupRequest;
import com.playground.exception.ForbiddenException;
import com.playground.exception.UnauthorizedException;
import com.playground.model.Role;
import com.playground.model.User;
import com.playground.repository.UserRepository;
import com.playground.security.AppUserPrincipal;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Registration and credential checks. Storing the result in the HTTP session is the controller's job. */
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authManager;
    private final PlaygroundProperties props;

    public AuthService(UserRepository users, PasswordEncoder encoder, AuthenticationManager authManager,
                       PlaygroundProperties props) {
        this.users = users;
        this.encoder = encoder;
        this.authManager = authManager;
        this.props = props;
    }

    /** Creates the account. Admin accounts require the configured registration key. */
    @Transactional
    public void register(SignupRequest req) {
        if (req.role() == Role.ADMIN && !adminKeyMatches(req.adminKey())) {
            throw new ForbiddenException("Invalid admin registration key");
        }
        if (users.existsByUsernameIgnoreCase(req.username())) {
            throw new IllegalArgumentException("Username is already taken");
        }
        if (users.existsByEmailIgnoreCase(req.email())) {
            throw new IllegalArgumentException("An account with this email already exists");
        }
        users.save(new User(req.fullName().strip(), req.username().strip(), req.email().strip().toLowerCase(),
                encoder.encode(req.password()), req.role()));
    }

    /**
     * Verifies the credentials and that the account matches the selected login tab.
     *
     * @return the authenticated token, ready to be put into the security context
     */
    public Authentication authenticate(LoginRequest req) {
        Authentication auth;
        try {
            auth = authManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(req.login().strip(), req.password()));
        } catch (AuthenticationException e) {
            throw new UnauthorizedException("Invalid username/email or password");
        }
        AppUserPrincipal principal = (AppUserPrincipal) auth.getPrincipal();
        if (principal.getRole() != req.role()) {
            String other = principal.getRole() == Role.ADMIN ? "Admin" : "Student";
            throw new UnauthorizedException(
                    "This is a " + other.toLowerCase() + " account. Please use the " + other + " login.");
        }
        return auth;
    }

    private boolean adminKeyMatches(String provided) {
        String expected = props.adminSignupKey();
        if (expected == null || expected.isBlank() || provided == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8));
    }
}

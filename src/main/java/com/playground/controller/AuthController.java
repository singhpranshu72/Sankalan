package com.playground.controller;

import com.playground.dto.auth.LoginRequest;
import com.playground.dto.auth.SignupRequest;
import com.playground.dto.auth.UserResponse;
import com.playground.exception.UnauthorizedException;
import com.playground.security.AppUserPrincipal;
import com.playground.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Sign up, sign in and "who am I". Logout is handled by Spring Security at POST /api/auth/logout. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final SecurityContextRepository contextRepository;

    public AuthController(AuthService authService, SecurityContextRepository contextRepository) {
        this.authService = authService;
        this.contextRepository = contextRepository;
    }

    /**
     * Returns the signed-in user, or 401. Also touches the CSRF token so the
     * XSRF-TOKEN cookie is issued before the page makes any POST.
     */
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AppUserPrincipal principal, CsrfToken csrf) {
        csrf.getToken();
        if (principal == null) {
            throw new UnauthorizedException("Not signed in");
        }
        return UserResponse.from(principal);
    }

    /** Registers the account and signs the user in straight away. */
    @PostMapping("/signup")
    public UserResponse signup(@Valid @RequestBody SignupRequest req,
                               HttpServletRequest request, HttpServletResponse response) {
        authService.register(req);
        return login(new LoginRequest(req.username(), req.password(), req.role()), request, response);
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest req,
                              HttpServletRequest request, HttpServletResponse response) {
        Authentication auth = authService.authenticate(req);

        // Prevent session fixation, then store the authenticated context in the session.
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
        return UserResponse.from((AppUserPrincipal) auth.getPrincipal());
    }
}

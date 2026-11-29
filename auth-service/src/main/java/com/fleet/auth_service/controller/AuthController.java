package com.fleet.auth_service.controller;

import com.fleet.auth_service.dto.LoginRequest;
import com.fleet.auth_service.entity.User;
import com.fleet.auth_service.repository.UserRepository;
import com.fleet.auth_service.service.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(UserRepository repository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        User user = repository.findByUsername(request.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        return new AuthResponse(jwtService.generateToken(user.getUsername(), user.getRole()), user.getUsername(), user.getRole());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegistrationRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase(java.util.Locale.ROOT);
        if (repository.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already registered");
        }
        if (repository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email address is already registered");
        }
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("USER");
        User saved;
        try {
            // Flush here so a concurrent duplicate insert is translated before the HTTP response is committed.
            saved = repository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            if (isDuplicateKey(exception)) {
                String constraint = duplicateConstraint(exception);
                String field = constraint.contains("email") ? "Email address" : "Username";
                throw new ResponseStatusException(HttpStatus.CONFLICT, field + " is already registered");
            }
            throw exception;
        }
        return new AuthResponse(jwtService.generateToken(saved.getUsername(), saved.getRole()), username, saved.getRole());
    }

    private boolean isDuplicateKey(Throwable exception) {
        return !duplicateConstraint(exception).isEmpty();
    }

    private String duplicateConstraint(Throwable exception) {
        StringBuilder messages = new StringBuilder();
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.sql.SQLException sqlException &&
                    (sqlException.getErrorCode() == 1062 || "23505".equals(sqlException.getSQLState()))) {
                if (sqlException.getMessage() != null) messages.append(' ').append(sqlException.getMessage());
                messages.append(" duplicate");
            }
            String message = cause.getMessage();
            if (message != null) {
                String normalized = message.toLowerCase(java.util.Locale.ROOT);
                if (normalized.contains("duplicate entry") || normalized.contains("duplicate key") ||
                        normalized.contains("unique constraint")) {
                    messages.append(' ').append(normalized);
                }
            }
        }
        return messages.toString().toLowerCase(java.util.Locale.ROOT);
    }

    @GetMapping("/me")
    public AuthResponse me(Authentication authentication) {
        return new AuthResponse(null, authentication.getName(), authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority().replaceFirst("^ROLE_", "")).findFirst().orElse("USER"));
    }

    public record RegistrationRequest(@NotBlank @Size(max = 100) String name,
                                      @NotBlank @jakarta.validation.constraints.Email @Size(max = 100) String email,
                                      @NotBlank @Size(min = 3, max = 80) String username,
                                      @NotBlank @Size(min = 8, max = 128) String password) {}
    public record AuthResponse(String token, String username, String role) {}
}

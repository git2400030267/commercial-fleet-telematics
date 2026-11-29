package com.fleet.auth_service.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fleet.auth_service.entity.User;
import com.fleet.auth_service.exception.ApiExceptionHandler;
import com.fleet.auth_service.repository.UserRepository;
import com.fleet.auth_service.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.ResponseStatus;

class AuthControllerTest {
    private UserRepository repository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthController controller;

    @BeforeEach
    void setUp() {
        repository = org.mockito.Mockito.mock(UserRepository.class);
        passwordEncoder = org.mockito.Mockito.mock(PasswordEncoder.class);
        jwtService = org.mockito.Mockito.mock(JwtService.class);
        controller = new AuthController(repository, passwordEncoder, jwtService);
    }

    @Test
    void registersHashedPasswordAndReturnsOnlyPublicFields() throws Exception {
        when(repository.existsByUsernameIgnoreCase("operator")).thenReturn(false);
        when(repository.existsByEmailIgnoreCase("operator@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("bcrypt-hash");
        when(repository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken("operator", "USER")).thenReturn("signed-token");

        AuthController.AuthResponse response = controller.register(
                new AuthController.RegistrationRequest("Fleet Operator", "Operator@Example.com", "operator", "password123"));

        assertEquals("signed-token", response.token());
        assertEquals("operator", response.username());
        assertEquals("USER", response.role());
        assertEquals(HttpStatus.CREATED, AuthController.class
                .getMethod("register", AuthController.RegistrationRequest.class)
                .getAnnotation(ResponseStatus.class).value());
        var saved = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(repository).saveAndFlush(saved.capture());
        assertEquals("Fleet Operator", saved.getValue().getName());
        assertEquals("operator@example.com", saved.getValue().getEmail());
        assertEquals("bcrypt-hash", saved.getValue().getPassword());
        assertFalse(new ObjectMapper().writeValueAsString(response).contains("bcrypt-hash"));
    }

    @Test
    void existingUsernameReturnsConflictWithoutInsert() {
        when(repository.existsByUsernameIgnoreCase("operator")).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                controller.register(new AuthController.RegistrationRequest("Fleet Operator", "operator@example.com", "operator", "password123")));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        var handled = new ApiExceptionHandler().status(exception);
        assertEquals(HttpStatus.CONFLICT, handled.getStatusCode());
        verify(repository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void existingEmailReturnsConflictWithoutInsert() {
        when(repository.existsByUsernameIgnoreCase("operator")).thenReturn(false);
        when(repository.existsByEmailIgnoreCase("operator@example.com")).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                controller.register(new AuthController.RegistrationRequest("Fleet Operator", "operator@example.com", "operator", "password123")));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(repository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void concurrentDuplicateInsertReturnsConflict() {
        when(repository.existsByUsernameIgnoreCase("operator")).thenReturn(false);
        when(repository.existsByEmailIgnoreCase("operator@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("bcrypt-hash");
        when(repository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for email"));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                controller.register(new AuthController.RegistrationRequest("Fleet Operator", "operator@example.com", "operator", "password123")));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals("Email address is already registered", exception.getReason());
    }
}

package com.ehp.backend.auth.service.impl;

import com.ehp.backend.auth.dto.LoginRequest;
import com.ehp.backend.auth.dto.RegisterRequest;
import com.ehp.backend.auth.service.EmailVerificationService;
import com.ehp.backend.common.security.JwtService;
import com.ehp.backend.user.entity.Role;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

class AuthServiceImplTest {
    private UserRepository users;
    private PasswordEncoder passwordEncoder;
    private AuthenticationManager authenticationManager;
    private JwtService jwtService;
    private EmailVerificationService emailVerificationService;
    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        authenticationManager = mock(AuthenticationManager.class);
        jwtService = mock(JwtService.class);
        emailVerificationService = mock(EmailVerificationService.class);
        service = new AuthServiceImpl(
                users, passwordEncoder, authenticationManager, jwtService,
                emailVerificationService);
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-password");
    }

    @Test
    void publicRegistrationIgnoresForgedDoctorRoleAndCreatesPatient() throws Exception {
        RegisterRequest request = new ObjectMapper().readValue("""
                {
                  "fullName": "Test Patient",
                  "email": "PATIENT@example.test",
                  "password": "SecurePass123",
                  "phoneNumber": "9876543210",
                  "role": "DOCTOR"
                }
                """, RegisterRequest.class);
        when(users.findByEmail("patient@example.test")).thenReturn(Optional.empty());
        when(users.findByPhoneNumber("9876543210")).thenReturn(Optional.empty());
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        String result = service.register(request);

        assertTrue(result.contains("OTP has been sent"));
        var savedUser = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).save(savedUser.capture());
        assertEquals(Role.PATIENT, savedUser.getValue().getRole());
        assertFalse(savedUser.getValue().getEnabled());
        verify(emailVerificationService).generateAndSendOtp("patient@example.test");
    }

    @Test
    void pendingRegistrationIsResetToPatientAndResendsOtp() {
        User pending = User.builder()
                .id(25L)
                .email("patient@example.test")
                .phoneNumber("9876543210")
                .fullName("Existing Doctor Role")
                .role(Role.DOCTOR)
                .enabled(false)
                .build();
        when(users.findByEmail("patient@example.test")).thenReturn(Optional.of(pending));
        when(users.findByPhoneNumber("9876543210")).thenReturn(Optional.of(pending));
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.register(RegisterRequest.builder()
                .fullName("Test Patient")
                .email("patient@example.test")
                .password("SecurePass123")
                .phoneNumber("9876543210")
                .build());

        assertEquals(Role.PATIENT, pending.getRole());
        assertFalse(pending.getEnabled());
        verify(emailVerificationService).generateAndSendOtp("patient@example.test");
    }

    @Test
    void registrationValidationStillRequiresValidContactAndPassword() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        RegisterRequest request = RegisterRequest.builder()
                .fullName("Te")
                .email("not-an-email")
                .password("short")
                .phoneNumber("123")
                .build();

        var violations = validator.validate(request);

        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("fullName")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("email")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("password")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("phoneNumber")));
    }

    @Test
    void loginStillAuthenticatesAndReturnsExistingAccountRole() {
        User patient = User.builder()
                .id(25L)
                .email("patient@example.test")
                .fullName("Test Patient")
                .phoneNumber("9876543210")
                .role(Role.PATIENT)
                .enabled(true)
                .build();
        UserDetails principal = org.springframework.security.core.userdetails.User
                .withUsername(patient.getEmail())
                .password("encoded-password")
                .authorities("ROLE_PATIENT")
                .build();
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        when(users.findByEmail(patient.getEmail())).thenReturn(Optional.of(patient));
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenReturn(authentication);
        when(jwtService.generateToken(principal)).thenReturn("signed-token");

        LoginRequest request = new LoginRequest();
        request.setEmail(patient.getEmail());
        request.setPassword("SecurePass123");
        var response = service.login(request);

        assertEquals("signed-token", response.getToken());
        assertEquals("PATIENT", response.getRole());
        verify(authenticationManager).authenticate(any(Authentication.class));
    }
}

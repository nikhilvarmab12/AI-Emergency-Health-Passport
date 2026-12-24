package com.ehp.backend.common.exception;

import com.ehp.backend.common.dto.ApiResponse;
import org.apache.coyote.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void unexpectedRuntimeFailureDoesNotExposeExceptionMessage() {
        String internalDetail = "internal database connection detail";

        ResponseEntity<ApiResponse> response = handler.handleRuntimeException(
                new IllegalStateException(internalDetail)
        );

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertFalse(response.getBody().isSuccess());
        assertNotEquals(internalDetail, response.getBody().getMessage());
        assertEquals(
                "An unexpected server error occurred. Please try again later.",
                response.getBody().getMessage()
        );
    }

    @Test
    void invalidCredentialsReturnOneGenericUnauthorizedResponse() {
        ResponseEntity<ApiResponse> missingUser = handler.handleInvalidCredentials(
                new InvalidCredentialsException("different internal detail")
        );
        ResponseEntity<ApiResponse> wrongPassword = handler.handleAuthenticationFailure(
                new BadCredentialsException("provider detail")
        );

        assertEquals(HttpStatus.UNAUTHORIZED, missingUser.getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, wrongPassword.getStatusCode());
        assertEquals(missingUser.getBody().getMessage(), wrongPassword.getBody().getMessage());
        assertEquals("Invalid email or password.", missingUser.getBody().getMessage());
    }

    @Test
    void notFoundAndKnownOtpErrorsKeepExpectedClientResponses() throws Exception {
        ResponseEntity<ApiResponse> missing = handler.handleResourceNotFound(
                new ResourceNotFoundException("Patient profile not found")
        );
        ResponseEntity<ApiResponse> invalidOtp = handler.handleBadRequest(
                new BadRequestException("Invalid OTP.")
        );

        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
        assertEquals("Patient profile not found", missing.getBody().getMessage());
        assertEquals(HttpStatus.BAD_REQUEST, invalidOtp.getStatusCode());
        assertEquals("Invalid OTP.", invalidOtp.getBody().getMessage());
    }

    @Test
    void responseStatusExceptionPreservesItsIntendedStatus() {
        ResponseEntity<ApiResponse> response = handler.handleResponseStatus(
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid token.")
        );

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals("Invalid token.", response.getBody().getMessage());
    }
}

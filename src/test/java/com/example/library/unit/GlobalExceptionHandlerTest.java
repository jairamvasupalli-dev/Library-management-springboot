package com.example.library.unit;

import com.example.library.dto.ApiError;
import com.example.library.exception.BookNotAvailableException;
import com.example.library.exception.DuplicateIsbnException;
import com.example.library.exception.GlobalExceptionHandler;
import com.example.library.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link GlobalExceptionHandler} covering the branches that are
 * awkward to provoke through the full HTTP stack (concurrency, malformed body,
 * unexpected errors, and the non-servlet request fallback).
 */
@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private static final Instant NOW = Instant.parse("2026-06-24T10:15:30Z");

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler(Clock.fixed(NOW, ZoneOffset.UTC));

    private ServletWebRequest servletRequest(String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        return new ServletWebRequest(request);
    }

    @Test
    @DisplayName("maps not-found to 404 and stamps the fixed clock")
    void mapsNotFound() {
        ResponseEntity<ApiError> response =
                handler.handleNotFound(ResourceNotFoundException.book(1L), servletRequest("/api/v1/books/1"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        ApiError body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.timestamp()).isEqualTo(NOW);
        assertThat(body.path()).isEqualTo("/api/v1/books/1");
        assertThat(body.message()).contains("Book not found");
    }

    @Test
    @DisplayName("maps business conflicts to 409")
    void mapsConflict() {
        ResponseEntity<ApiError> response =
                handler.handleConflict(new DuplicateIsbnException("123"), servletRequest("/api/v1/books"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error()).isEqualTo("Conflict");
    }

    @Test
    @DisplayName("maps optimistic-lock failures to 409 with a retry hint")
    void mapsConcurrency() {
        ResponseEntity<ApiError> response = handler.handleConcurrency(
                new OptimisticLockingFailureException("stale"), servletRequest("/api/v1/books/1/borrow"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).contains("concurrently");
    }

    @Test
    @DisplayName("maps malformed JSON to 400")
    void mapsUnreadable() {
        ResponseEntity<ApiError> response = handler.handleUnreadable(
                new HttpMessageNotReadableException("bad", (org.springframework.http.HttpInputMessage) null),
                servletRequest("/api/v1/books"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).contains("Malformed JSON");
    }

    @Test
    @DisplayName("maps unanticipated errors to 500 without leaking details")
    void mapsUnexpected() {
        ResponseEntity<ApiError> response = handler.handleUnexpected(
                new IllegalStateException("boom with secrets"), servletRequest("/api/v1/books"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("An unexpected error occurred");
    }

    @Test
    @DisplayName("falls back to the request description for non-servlet requests")
    void fallsBackForNonServletRequest() {
        WebRequest nonServlet = mock(WebRequest.class);
        when(nonServlet.getDescription(false)).thenReturn("non-servlet");

        ResponseEntity<ApiError> response =
                handler.handleConflict(new BookNotAvailableException(1L), nonServlet);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().path()).isEqualTo("non-servlet");
    }
}

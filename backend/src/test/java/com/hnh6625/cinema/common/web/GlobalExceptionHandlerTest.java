package com.hnh6625.cinema.common.web;


import com.hnh6625.cinema.common.exception.ConflictException;
import com.hnh6625.cinema.common.exception.InvalidRequestException;
import com.hnh6625.cinema.common.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

public class GlobalExceptionHandlerTest {
    @Test
    void handleConflict_returns409WithMessage() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ConflictException exception = new ConflictException("duplicate");

        ProblemDetail result = handler.handleConflict(exception);

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getDetail()).isEqualTo("duplicate");
    }

    @Test
    void handleInvalidRequest_returns400WithMessage() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        InvalidRequestException exception = new InvalidRequestException("message");

        ProblemDetail result = handler.handleInvalidRequest(exception);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getDetail()).isEqualTo("message");
    }

    @Test
    void handleUnauthorized_returns401WithMessage() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        UnauthorizedException exception = new UnauthorizedException("message");

        ProblemDetail result = handler.handleUnauthorized(exception);

        assertThat(result.getStatus()).isEqualTo(401);
        assertThat(result.getDetail()).isEqualTo("message");

    }

    @Test
    void handleNotFound_returns404WithMessage() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        NotFoundException exception = new NotFoundException("message");

        ProblemDetail result = handler.handleNotFound(exception);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getDetail()).isEqualTo("message");
    }

    @Test
    void handleOptimisticLock_returns409WithoutLeakingInternals() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ObjectOptimisticLockingFailureException exception =
                new ObjectOptimisticLockingFailureException(Object.class, 5L);

        ProblemDetail result = handler.handleOptimisticLock(exception);

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getDetail())
                .isEqualTo("The record was changed by someone else. Reload it and try again.")
                .doesNotContain("Object");
    }

    @Test
    void handleDataIntegrity_whenUniqueViolation_returns409WithFixedMessage() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "could not execute statement",
                new SQLException("duplicate key", "23505"));

        ProblemDetail result = handler.handleDataIntegrity(exception);

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getDetail()).isEqualTo("The request conflicts with existing data.");
    }

    @Test
    void handleDataIntegrity_whenUniqueViolationIsNestedDeeper_returns409() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "could not execute statement",
                new RuntimeException("wrapper", new SQLException("duplicate key", "23505")));

        ProblemDetail result = handler.handleDataIntegrity(exception);

        assertThat(result.getStatus()).isEqualTo(409);
    }

    @Test
    void handleDataIntegrity_whenUniqueViolation_doesNotLeakConstraintName() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "constraint [ux_rooms_name] violated",
                new SQLException("Key (name)=(Room 1) already exists: ux_rooms_name", "23505"));

        ProblemDetail result = handler.handleDataIntegrity(exception);

        assertThat(result.getDetail())
                .doesNotContain("ux_rooms_name")
                .doesNotContain("Room 1");
    }

    @Test
    void handleDataIntegrity_whenOtherViolation_returns500WithoutLeakingInternals() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "null value in column \"name\" violates not-null constraint",
                new SQLException("null value in column name", "23502"));

        ProblemDetail result = handler.handleDataIntegrity(exception);

        assertThat(result.getStatus()).isEqualTo(500);
        assertThat(result.getDetail())
                .isEqualTo("Unexpected server error.")
                .doesNotContain("name");
    }
}

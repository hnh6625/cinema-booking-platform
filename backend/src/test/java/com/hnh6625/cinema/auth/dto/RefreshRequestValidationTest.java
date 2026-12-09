package com.hnh6625.cinema.auth.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class RefreshRequestValidationTest {
    private static final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private List<String> violatedProperties(String refreshToken) {
        return validator.validate(new RefreshRequest(refreshToken)).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .toList();
    }

    @Test
    void validRequest_hasNoViolations() {
        assertThat(violatedProperties("some-refresh-token")).isEmpty();
    }

    @Test
    void refreshToken_whenNull_isRejected() {
        assertThat(violatedProperties(null)).containsExactly("refreshToken");
    }

    @Test
    void refreshToken_whenEmpty_isRejected() {
        assertThat(violatedProperties("")).containsExactly("refreshToken");
    }

    @Test
    void refreshToken_whenOnlySpaces_isRejected() {
        assertThat(violatedProperties("   ")).containsExactly("refreshToken");
    }

    @Test
    void refreshToken_of255Characters_isAccepted() {
        assertThat(violatedProperties("a".repeat(255))).isEmpty();
    }

    @Test
    void refreshToken_of256Characters_isRejected() {
        assertThat(violatedProperties("a".repeat(256))).containsExactly("refreshToken");
    }

    @Test
    void toString_doesNotContainTheToken() {
        String token = "secret-refresh-token";

        assertThat(new RefreshRequest(token).toString()).doesNotContain(token);
    }
}
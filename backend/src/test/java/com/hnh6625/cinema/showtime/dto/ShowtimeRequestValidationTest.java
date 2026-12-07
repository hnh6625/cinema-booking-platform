package com.hnh6625.cinema.showtime.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

public class ShowtimeRequestValidationTest {
    private static final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    private static final Instant START = Instant.parse("2026-12-01T18:00:00Z");

    private Set<String> violatedProperties(ShowtimeRequest request) {
        return validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void validRequest_hasNoViolations() {
        assertThat(violatedProperties(new ShowtimeRequest(1L, 2L, START, 100000L, 20000L)))
                .isEmpty();
    }

    @Test
    void missingMovieId_isRejected() {
        assertThat(violatedProperties(new ShowtimeRequest(null, 2L, START, 100000L, 20000L)))
                .containsExactly("movieId");
    }

    @Test
    void missingRoomId_isRejected() {
        assertThat(violatedProperties(new ShowtimeRequest(1L, null, START, 100000L, 20000L)))
                .containsExactly("roomId");
    }

    @Test
    void missingStartTime_isRejected() {
        assertThat(violatedProperties(new ShowtimeRequest(1L, 2L, null, 100000L, 20000L)))
                .containsExactly("startTime");
    }

    @Test
    void basePrice_mustBePresentAndNotNegative_butZeroIsAccepted() {
        assertThat(violatedProperties(new ShowtimeRequest(1L, 2L, START, null, 20000L)))
                .containsExactly("basePrice");
        assertThat(violatedProperties(new ShowtimeRequest(1L, 2L, START, -1L, 20000L)))
                .containsExactly("basePrice");
        assertThat(violatedProperties(new ShowtimeRequest(1L, 2L, START, 0L, 20000L)))
                .isEmpty();
    }

    @Test
    void vipSurcharge_mustBePresentAndNotNegative_butZeroIsAccepted() {
        assertThat(violatedProperties(new ShowtimeRequest(1L, 2L, START, 100000L, null)))
                .containsExactly("vipSurcharge");
        assertThat(violatedProperties(new ShowtimeRequest(1L, 2L, START, 100000L, -1L)))
                .containsExactly("vipSurcharge");
        assertThat(violatedProperties(new ShowtimeRequest(1L, 2L, START, 100000L, 0L)))
                .isEmpty();
    }
}
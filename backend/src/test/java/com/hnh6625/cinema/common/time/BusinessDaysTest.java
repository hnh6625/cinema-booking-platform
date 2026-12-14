package com.hnh6625.cinema.common.time;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;


public class BusinessDaysTest {
    @Test
    void of_returnsMidnightToMidnightInVietnamTimeAsUtcInstants() {
        BusinessDays.Range range = BusinessDays.of(LocalDate.of(2026, 12, 20));

        assertThat(range.from()).isEqualTo(Instant.parse("2026-12-19T17:00:00Z"));
        assertThat(range.to()).isEqualTo(Instant.parse("2026-12-20T17:00:00Z"));
    }

    @Test
    void of_lastSecondOfTheDayBelongsToItAndMidnightBelongsToTheNextDay() {
        BusinessDays.Range range = BusinessDays.of(LocalDate.of(2026, 12, 20));
        Instant lastSecond = Instant.parse("2026-12-20T16:59:59Z");
        Instant midnight = Instant.parse("2026-12-20T17:00:00Z");

        assertThat(lastSecond.compareTo(range.from())).isGreaterThanOrEqualTo(0);
        assertThat(lastSecond).isBefore(range.to());

        assertThat(midnight.compareTo(range.to())).isGreaterThanOrEqualTo(0);
    }

    @Test
    void of_consecutiveDaysShareTheirBoundary() {
        BusinessDays.Range today = BusinessDays.of(LocalDate.of(2026, 12, 20));
        BusinessDays.Range tomorrow = BusinessDays.of(LocalDate.of(2026, 12, 21));

        assertThat(today.to()).isEqualTo(tomorrow.from());
    }
}

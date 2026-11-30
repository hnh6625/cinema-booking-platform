package com.hnh6625.cinema.showtime.dto;

import com.hnh6625.cinema.showtime.entity.Showtime;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

public class ShowtimeResponseTest {
    @Test
    void from_mapsAllFields() {
        Instant start = Instant.parse("2026-12-01T18:00:00Z");
        Instant end = Instant.parse("2026-12-01T20:00:00Z");
        Instant blockedUntil = Instant.parse("2026-12-01T20:15:00Z");
        Showtime showtime = new Showtime(1L, 2L, start, end, blockedUntil, 100000L, 20000L,
                Instant.parse("2026-11-01T00:00:00Z"));
        ReflectionTestUtils.setField(showtime, "id", 7L);

        ShowtimeResponse response = ShowtimeResponse.from(showtime);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.movieId()).isEqualTo(1L);
        assertThat(response.roomId()).isEqualTo(2L);
        assertThat(response.startTime()).isEqualTo(start);
        assertThat(response.endTime()).isEqualTo(end);
        assertThat(response.blockedUntil()).isEqualTo(blockedUntil);
        assertThat(response.basePrice()).isEqualTo(100000L);
        assertThat(response.vipSurcharge()).isEqualTo(20000L);
    }
}
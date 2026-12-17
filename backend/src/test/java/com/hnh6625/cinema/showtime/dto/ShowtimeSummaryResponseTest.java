package com.hnh6625.cinema.showtime.dto;

import com.hnh6625.cinema.cinema.dto.RoomInfo;
import com.hnh6625.cinema.showtime.entity.Showtime;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

public class ShowtimeSummaryResponseTest {
    private static final Instant START = Instant.parse("2026-12-20T10:00:00Z");

    @Test
    void of_copiesShowtimeFieldsAndRoomDetails() {
        Showtime showtime = new Showtime(1L, 10L, START, START.plusSeconds(7200),
                START.plusSeconds(8100), 90000L, 20000L, Instant.parse("2026-11-01T00:00:00Z"));
        ReflectionTestUtils.setField(showtime, "id", 7L);
        RoomInfo room = new RoomInfo(10L, "Room 1", 5L, "CGV");

        ShowtimeSummaryResponse response = ShowtimeSummaryResponse.of(showtime, room);

        assertThat(response).isEqualTo(new ShowtimeSummaryResponse(
                7L, START, START.plusSeconds(7200), 90000L, 20000L, 10L, "Room 1", 5L, "CGV"));
    }
}
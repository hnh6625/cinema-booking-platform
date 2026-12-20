package com.hnh6625.cinema.migration;

import com.hnh6625.cinema.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
public class IndexMigrationTest extends AbstractIntegrationTest {
    @Autowired
    private JdbcTemplate jdbc;

    private String indexDefinition(String indexName) {
        List<String> definitions = jdbc.queryForList(
                "select indexdef from pg_indexes where schemaname = current_schema() and indexname = ?",
                String.class, indexName);
        return definitions.isEmpty() ? null : definitions.get(0);
    }

    @Test
    void refreshTokens_hasIndexOnUserId() {
        assertThat(indexDefinition("ix_refresh_tokens_user_id")).contains("(user_id)");
    }

    @Test
    void movieGenres_hasIndexOnGenreId() {
        assertThat(indexDefinition("ix_movie_genres_genre_id")).contains("(genre_id)");
    }

    @Test
    void showtimes_hasIndexOnMovieIdThenStartTime() {
        assertThat(indexDefinition("ix_showtimes_movie_start")).contains("(movie_id, start_time)");
    }

    @Test
    void bookings_hasIndexOnShowtimeId() {
        assertThat(indexDefinition("ix_bookings_showtime_id")).contains("(showtime_id)");
    }

    @Test
    void bookings_hasPartialIndexOnExpiresAtForPendingOnly() {
        assertThat(indexDefinition("ix_bookings_pending_expires_at"))
                .contains("(expires_at)")
                .contains("PENDING");
    }

    @Test
    void bookingSeats_hasIndexOnShowtimeSeatId() {
        assertThat(indexDefinition("ix_booking_seats_showtime_seat_id")).contains("(showtime_seat_id)");
    }

    @Test
    void showtimeSeats_hasIndexOnBookingId() {
        assertThat(indexDefinition("ix_showtime_seats_booking_id")).contains("(booking_id)");
    }
}
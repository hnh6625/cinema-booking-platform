package com.hnh6625.cinema.migration;

import com.hnh6625.cinema.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
public class ShowtimeTableMigrationTest extends AbstractIntegrationTest {
    @Autowired
    private JdbcTemplate jdbc;

    private OffsetDateTime at(int hour, int minute) {
        return OffsetDateTime.of(2026, 12, 1, hour, minute, 0, 0, ZoneOffset.UTC);
    }

    private Long insertMovie() {
        return jdbc.queryForObject("""
                insert into movies (title, description, duration_minutes, age_rating, status,
                                    version, created_at, updated_at)
                values ('Test movie', 'desc', 120, 'T13', 'NOW_SHOWING', 0, now(), now())
                returning id
                """, Long.class);
    }

    private Long insertRoom(String name) {
        Long cinemaId = jdbc.queryForObject("""
                insert into cinemas (name, address, version)
                values ('CGV', 'Some address', 0)
                returning id
                """, Long.class);
        return jdbc.queryForObject("""
                insert into rooms (cinema_id, name, version)
                values (?, ?, 0)
                returning id
                """, Long.class, cinemaId, name);
    }

    private void insertShowtime(Long movieId, Long roomId, OffsetDateTime start,
                                OffsetDateTime end, OffsetDateTime blockedUntil,
                                long basePrice, long vipSurcharge) {
        jdbc.update("""
                insert into showtimes (movie_id, room_id, start_time, end_time, blocked_until,
                                       base_price, vip_surcharge, version, created_at)
                values (?, ?, ?, ?, ?, ?, ?, 0, now())
                """, movieId, roomId, start, end, blockedUntil, basePrice, vipSurcharge);
    }

    private void insertShowtime(Long movieId, Long roomId, OffsetDateTime start,
                                OffsetDateTime end, OffsetDateTime blockedUntil) {
        insertShowtime(movieId, roomId, start, end, blockedUntil, 100000, 0);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    @Test
    void validShowtimeCanBeInserted() {
        insertShowtime(insertMovie(), insertRoom("Room 1"), at(18, 0), at(20, 0), at(20, 15));

        assertThat(count("showtimes")).isEqualTo(1);
    }

    @Test
    void endMustBeAfterStart() {
        Long movieId = insertMovie();
        Long roomId = insertRoom("Room 1");

        assertThatThrownBy(() -> insertShowtime(movieId, roomId, at(18, 0), at(17, 0), at(20, 15)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void blockedUntilMustBeAfterEnd() {
        Long movieId = insertMovie();
        Long roomId = insertRoom("Room 1");

        assertThatThrownBy(() -> insertShowtime(movieId, roomId, at(18, 0), at(20, 0), at(20, 0)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void basePriceMustNotBeNegative() {
        Long movieId = insertMovie();
        Long roomId = insertRoom("Room 1");

        assertThatThrownBy(() -> insertShowtime(movieId, roomId, at(18, 0), at(20, 0), at(20, 15), -1, 0))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void vipSurchargeMustNotBeNegative() {
        Long movieId = insertMovie();
        Long roomId = insertRoom("Room 1");

        assertThatThrownBy(() -> insertShowtime(movieId, roomId, at(18, 0), at(20, 0), at(20, 15), 100000, -1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameTimeInDifferentRoomsIsAllowed() {
        Long movieId = insertMovie();
        insertShowtime(movieId, insertRoom("Room 1"), at(18, 0), at(20, 0), at(20, 15));
        insertShowtime(movieId, insertRoom("Room 2"), at(18, 0), at(20, 0), at(20, 15));

        assertThat(count("showtimes")).isEqualTo(2);
    }

    @Test
    void movieWithShowtimesCannotBeDeleted() {
        Long movieId = insertMovie();
        insertShowtime(movieId, insertRoom("Room 1"), at(18, 0), at(20, 0), at(20, 15));

        assertThatThrownBy(() -> jdbc.update("delete from movies where id = ?", movieId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void roomWithShowtimesCannotBeDeleted() {
        Long roomId = insertRoom("Room 1");
        insertShowtime(insertMovie(), roomId, at(18, 0), at(20, 0), at(20, 15));

        assertThatThrownBy(() -> jdbc.update("delete from rooms where id = ?", roomId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void overlappingShowtimesInSameRoomAreRejected() {
        Long movieId = insertMovie();
        Long roomId = insertRoom("Room 1");
        insertShowtime(movieId, roomId, at(18, 0), at(20, 0), at(20, 15));

        assertThatThrownBy(() -> insertShowtime(movieId, roomId, at(19, 0), at(21, 0), at(21, 15)))
                .isInstanceOf(DataIntegrityViolationException.class);

    }

    @Test
    void overlapCountsTheCleaningBuffer() {
        Long movieId = insertMovie();
        Long roomId = insertRoom("Room 1");
        insertShowtime(movieId, roomId , at(18, 0), at(20, 0), at(20, 15));

        assertThatThrownBy(() -> insertShowtime(movieId, roomId, at(20, 5), at(22, 5), at(22, 20)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void backToBackShowtimesAreAllowed() {
        Long movieId = insertMovie();
        insertShowtime(movieId, insertRoom("Room 1"), at(18, 0), at(20, 0), at(20, 15));
        insertShowtime(movieId, insertRoom("Room 2"), at(20, 15), at(22, 15), at(22, 30));

        assertThat(count("showtimes")).isEqualTo(2);
    }
}

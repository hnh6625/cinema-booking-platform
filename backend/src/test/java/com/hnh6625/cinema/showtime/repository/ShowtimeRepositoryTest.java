package com.hnh6625.cinema.showtime.repository;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.showtime.entity.Showtime;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
public class ShowtimeRepositoryTest extends AbstractIntegrationTest {
    @Autowired
    private ShowtimeRepository showtimeRepository;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;

    private Instant at(int hour, int minute) {
        return LocalDateTime.of(2026,12,1, hour,minute).toInstant(ZoneOffset.UTC);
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

    private Showtime showtime(Long movieId, Long roomId, Instant start, Instant end,
                              Instant blockedUntil) {
        return new Showtime(movieId, roomId, start, end, blockedUntil,
                100000L, 20000L, Instant.parse("2026-11-01T00:00:00Z"));
    }

    private Long roomWithShowtime() {
        Long roomId = insertRoom("Room 1");
        showtimeRepository.save(
                showtime(insertMovie(), roomId, at(18, 0), at(20, 0), at(20, 15)));
        return roomId;
    }

    @Test
    void save_persistsAllFieldsAndStartsVersiontZero() {
        Long movieId = insertMovie();
        Long roomId = insertRoom("Room 1");
        Long id = showtimeRepository
                .save(showtime(movieId, roomId, at(18, 0), at(20, 0), at(20, 15))).getId();
        entityManager.flush();
        entityManager.clear();

        Showtime found = showtimeRepository.findById(id).orElseThrow();

        assertThat(found.getMovieId()).isEqualTo(movieId);
        assertThat(found.getRoomId()).isEqualTo(roomId);
        assertThat(found.getStartTime()).isEqualTo(at(18, 0));
        assertThat(found.getEndTime()).isEqualTo(at(20, 0));
        assertThat(found.getBlockedUntil()).isEqualTo(at(20, 15));
        assertThat(found.getBasePrice()).isEqualTo(100000L);
        assertThat(found.getVipSurcharge()).isEqualTo(20000L);
        assertThat(found.getVersion()).isEqualTo(0L);
    }

    @Test
    void existsByMovieId_isTrueOnlyForMovieWithShowTime() {
        Long withShowtime = insertMovie();
        Long without = insertMovie();
        showtimeRepository.save(
                showtime(withShowtime, insertRoom("Room 1"), at(18, 0), at(20, 0), at(20, 15)));
        entityManager.flush();

        assertThat(showtimeRepository.existsByMovieId(withShowtime)).isTrue();
        assertThat(showtimeRepository.existsByMovieId(without)).isFalse();
    }

    @Test
    void existsByRoomId_isTrueOnlyForRoomWithShowTime() {
        Long movieId = insertMovie();
        Long busyRoom = insertRoom("Room 1");
        Long emptyRoom = insertRoom("Room 2");
        showtimeRepository.save(showtime(movieId, busyRoom, at(18, 0), at(20, 0), at(20, 15)));
        entityManager.flush();

        assertThat(showtimeRepository.existsByRoomId(busyRoom)).isTrue();
        assertThat(showtimeRepository.existsByRoomId(emptyRoom)).isFalse();
    }

    @Test
    void existsOverlapping_isTrueWhenNewShowtimeStartsInsideExistingOne() {
        Long roomId = roomWithShowtime();
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlapping(roomId, at(19, 0), at(21, 15))).isTrue();
    }

    @Test
    void existsOverlapping_isTrueWhenNewShowtimeEndsInsideExistingOne() {
        Long roomId = roomWithShowtime();
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlapping(roomId, at(16, 0), at(18, 30))).isTrue();
    }

    @Test
    void existsOverlapping_isTrueWhenNewShowtimeIsContainedInExistingOne() {
        Long roomId = roomWithShowtime();
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlapping(roomId, at(18,30), at(19, 30))).isTrue();
    }

    @Test
    void existsOverlapping_isTrueWhenNewShowtimeContainsExistingOne() {
        Long roomId = roomWithShowtime();
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlapping(roomId, at(17,0), at(21, 0))).isTrue();
    }

    @Test
    void existsOverlapping_isFalseWhenNewShowtimeStartsRightAfterExistingOne() {
        Long roomId = roomWithShowtime();
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlapping(roomId, at(20,15), at(22, 30))).isFalse();
    }

    @Test
    void existsOverlapping_isFalseWhenNewShowtimeEndsRightBeforeExistingOne() {
        Long roomId = roomWithShowtime();
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlapping(roomId,at(15,45), at(18,0))).isFalse();
    }

    @Test
    void existsOverlapping_isFalseInDifferentRoom() {
        roomWithShowtime();
        Long otherRoomId = insertRoom("Room 2");
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlapping(otherRoomId, at(19,0), at(21,15))).isFalse();
    }

    @Test
    void existsOverlappingExcluding_isFalseForTheShowtimeItself() {
        Long roomId = insertRoom("Room 1");
        Long id = showtimeRepository
                .save(showtime(insertMovie(), roomId, at(18, 0), at(20, 0), at(20, 15)))
                .getId();
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlappingExcluding(roomId, at(18, 0), at(20, 15), id))
                .isFalse();
    }

    @Test
    void existsOverlappingExcluding_isTrueForAnotherShowtimeInTheSameRoom() {
        Long movieId = insertMovie();
        Long roomId = insertRoom("Room 1");
        Long firstId = showtimeRepository
                .save(showtime(movieId, roomId, at(18, 0), at(20, 0), at(20, 15)))
                .getId();
        showtimeRepository.save(showtime(movieId, roomId, at(21, 0), at(23, 0), at(23, 15)));
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlappingExcluding(roomId, at(22, 0), at(23, 15), firstId))
                .isTrue();
    }

    @Test
    void existsOverlappingExcluding_isFalseInDifferentRoom() {
        roomWithShowtime();
        Long otherRoomId = insertRoom("Room 2");
        entityManager.flush();

        assertThat(showtimeRepository.existsOverlappingExcluding(otherRoomId, at(19, 0), at(21, 15), 999_999L))
                .isFalse();
    }
}

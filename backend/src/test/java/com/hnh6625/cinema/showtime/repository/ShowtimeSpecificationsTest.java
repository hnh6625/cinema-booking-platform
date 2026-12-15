package com.hnh6625.cinema.showtime.repository;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.showtime.entity.Showtime;
import com.hnh6625.cinema.support.SqlFixtures;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
public class ShowtimeSpecificationsTest extends AbstractIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");

    @Autowired
    private ShowtimeRepository showtimeRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private EntityManager entityManager;

    private SqlFixtures fixtures;

    @BeforeEach
    void setUp() {
        fixtures = new SqlFixtures(jdbcTemplate);
    }

    private Long showtimeAt(Instant start) {
        return fixtures.insertShowtime(fixtures.insertMovie(), fixtures.insertRoom("Room 1"), start);
    }

    private List<Long> idsOf(Specification<Showtime> spec) {
        entityManager.flush();
        entityManager.clear();
        return showtimeRepository.findAll(spec).stream().map(Showtime::getId).toList();
    }

    @Test
    void forMovie_returnsOnlyShowtimesOfThatMovie() {
        Long movieA = fixtures.insertMovie();
        Long movieB = fixtures.insertMovie();
        Long room = fixtures.insertRoom("Room 1");
        Long ofA = fixtures.insertShowtime(movieA, room, NOW.plusSeconds(3600));
        fixtures.insertShowtime(movieB, fixtures.insertRoom("Room 2"), NOW.plusSeconds(3600));

        assertThat(idsOf(ShowtimeSpecifications.forMovie(movieA))).containsExactly(ofA);
    }

    @Test
    void startsAfter_excludesShowtimeStartingExactlyNow() {
        showtimeAt(NOW);

        assertThat(idsOf(ShowtimeSpecifications.startsAfter(NOW))).isEmpty();
    }

    @Test
    void startsAfter_includesShowtimeStartingOneSecondAfterNow() {
        Long id = showtimeAt(NOW.plusSeconds(1));

        assertThat(idsOf(ShowtimeSpecifications.startsAfter(NOW))).containsExactly(id);
    }

    @Test
    void startsAfter_excludesShowtimesInThePast() {
        showtimeAt(NOW.minusSeconds(3600));

        assertThat(idsOf(ShowtimeSpecifications.startsAfter(NOW))).isEmpty();
    }

    @Test
    void startsWithin_includesFromAndExcludesTo() {
        Instant from = Instant.parse("2026-12-20T17:00:00Z");
        Instant to = Instant.parse("2026-12-21T17:00:00Z");
        Long atFrom = showtimeAt(from);
        showtimeAt(to);

        assertThat(idsOf(ShowtimeSpecifications.startsWithin(from, to))).containsExactly(atFrom);
    }

    @Test
    void startsWithin_excludesOneSecondBeforeFromAndIncludesOneSecondBeforeTo() {
        Instant from = Instant.parse("2026-12-20T17:00:00Z");
        Instant to = Instant.parse("2026-12-21T17:00:00Z");
        showtimeAt(from.minusSeconds(1));
        Long lastInside = showtimeAt(to.minusSeconds(1));

        assertThat(idsOf(ShowtimeSpecifications.startsWithin(from, to))).containsExactly(lastInside);
    }

    @Test
    void inRooms_returnsOnlyShowtimesInThoseRooms() {
        Long movie = fixtures.insertMovie();
        Long room1 = fixtures.insertRoom("Room 1");
        Long room2 = fixtures.insertRoom("Room 2");
        Long room3 = fixtures.insertRoom("Room 3");
        Long in1 = fixtures.insertShowtime(movie, room1, NOW.plusSeconds(3600));
        Long in2 = fixtures.insertShowtime(movie, room2, NOW.plusSeconds(3600));
        fixtures.insertShowtime(movie, room3, NOW.plusSeconds(3600));

        assertThat(idsOf(ShowtimeSpecifications.inRooms(List.of(room1, room2))))
                .containsExactlyInAnyOrder(in1, in2);
    }

    @Test
    void combinedWithSort_ordersByStartTimeThenIdAndPaginates() {
        Long movie = fixtures.insertMovie();
        Long late = fixtures.insertShowtime(movie, fixtures.insertRoom("R1"), NOW.plusSeconds(7200));
        Long early = fixtures.insertShowtime(movie, fixtures.insertRoom("R2"), NOW.plusSeconds(3600));
        Long middle = fixtures.insertShowtime(movie, fixtures.insertRoom("R3"), NOW.plusSeconds(5400));
        entityManager.flush();
        entityManager.clear();

        Specification<Showtime> spec = ShowtimeSpecifications.forMovie(movie);
        spec = spec.and(ShowtimeSpecifications.startsAfter(NOW));
        Page<Showtime> page = showtimeRepository.findAll(spec,
                PageRequest.of(0, 2, Sort.by("startTime").and(Sort.by("id"))));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(Showtime::getId).containsExactly(early, middle);
    }
}
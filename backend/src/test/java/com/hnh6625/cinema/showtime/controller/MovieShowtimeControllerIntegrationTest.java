package com.hnh6625.cinema.showtime.controller;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.common.time.BusinessDays;
import com.hnh6625.cinema.support.SqlFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
public class MovieShowtimeControllerIntegrationTest extends AbstractIntegrationTest {
    private static final Instant FUTURE =
            Instant.now().plus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;

    private SqlFixtures fixtures;

    @BeforeEach
    void setUp() {
        fixtures = new SqlFixtures(jdbcTemplate);
    }

    private ResultActions list(Long movieId, String query) throws Exception {
        return mockMvc.perform(get("/api/v1/movies/" + movieId + "/showtimes" + query));
    }

    @Test
    void list_isPublicAndShowsRoomAndCinemaDetails() throws Exception {
        Long movie = fixtures.insertMovie();
        Long id = fixtures.insertShowtime(movie, fixtures.insertRoom("Room 1"), FUTURE);

        list(movie, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(id))
                .andExpect(jsonPath("$.content[0].roomName").value("Room 1"))
                .andExpect(jsonPath("$.content[0].cinemaName").value("CGV"))
                .andExpect(jsonPath("$.content[0].basePrice").value(100000));
    }

    @Test
    void list_doesNotExposeAdminOnlyFields() throws Exception {
        Long movie = fixtures.insertMovie();
        fixtures.insertShowtime(movie, fixtures.insertRoom("Room 1"), FUTURE);

        list(movie, "")
                .andExpect(jsonPath("$.content[0].version").doesNotExist())
                .andExpect(jsonPath("$.content[0].blockedUntil").doesNotExist());
    }

    @Test
    void list_withUnknownMovie_returns404() throws Exception {
        list(999_999L, "").andExpect(status().isNotFound());
    }

    @Test
    void list_withNoUpcomingShowtimes_returnsEmptyPage() throws Exception {
        Long movie = fixtures.insertMovie();

        list(movie, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void list_hidesShowtimesThatAlreadyStarted() throws Exception {
        Long movie = fixtures.insertMovie();
        fixtures.insertShowtime(movie, fixtures.insertRoom("Room 1"),
                Instant.now().minus(1, ChronoUnit.HOURS));

        list(movie, "").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void list_withDate_includesTheLastSecondOfThatVietnameseDay() throws Exception {
        LocalDate date = LocalDate.now(BusinessDays.ZONE).plusDays(30);
        BusinessDays.Range day = BusinessDays.of(date);
        Long movie = fixtures.insertMovie();
        Long lastSecond = fixtures.insertShowtime(movie, fixtures.insertRoom("Room 1"),
                day.to().minusSeconds(1));

        list(movie, "?date=" + date)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(lastSecond));
    }

    @Test
    void list_withDate_excludesMidnightOfTheNextDay() throws Exception {
        LocalDate date = LocalDate.now(BusinessDays.ZONE).plusDays(30);
        BusinessDays.Range day = BusinessDays.of(date);
        Long movie = fixtures.insertMovie();
        fixtures.insertShowtime(movie, fixtures.insertRoom("Room 1"), day.to());

        list(movie, "?date=" + date).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void list_withCinemaId_returnsOnlyThatCinemasShowtimes() throws Exception {
        Long movie = fixtures.insertMovie();
        Long roomA = fixtures.insertRoom("Room 1");
        Long roomB = fixtures.insertRoom("Room 2");
        Long inA = fixtures.insertShowtime(movie, roomA, FUTURE);
        fixtures.insertShowtime(movie, roomB, FUTURE);
        Long cinemaA = jdbcTemplate.queryForObject(
                "select cinema_id from rooms where id = ?", Long.class, roomA);

        list(movie, "?cinemaId=" + cinemaA)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(inA));
    }

    @Test
    void list_withUnknownCinemaId_returnsEmptyPageInsteadOf404() throws Exception {
        Long movie = fixtures.insertMovie();
        fixtures.insertShowtime(movie, fixtures.insertRoom("Room 1"), FUTURE);

        list(movie, "?cinemaId=999999")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void list_isSortedByStartTime() throws Exception {
        Long movie = fixtures.insertMovie();
        Long late = fixtures.insertShowtime(movie, fixtures.insertRoom("Room 1"),
                FUTURE.plusSeconds(7200));
        Long early = fixtures.insertShowtime(movie, fixtures.insertRoom("Room 2"), FUTURE);

        list(movie, "")
                .andExpect(jsonPath("$.content[0].id").value(early))
                .andExpect(jsonPath("$.content[1].id").value(late));
    }

    @Test
    void list_paginates() throws Exception {
        Long movie = fixtures.insertMovie();
        for (int i = 1; i <= 3; i++) {
            fixtures.insertShowtime(movie, fixtures.insertRoom("Room " + i),
                    FUTURE.plusSeconds(3600L * i));
        }

        list(movie, "?size=2&page=1")
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void list_withInvalidSize_returns400() throws Exception {
        Long movie = fixtures.insertMovie();

        list(movie, "?size=0").andExpect(status().isBadRequest());
    }

    @Test
    void list_withMalformedDate_returns400() throws Exception {
        Long movie = fixtures.insertMovie();

        list(movie, "?date=abc").andExpect(status().isBadRequest());
    }
}
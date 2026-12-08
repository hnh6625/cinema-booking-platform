package com.hnh6625.cinema.showtime.controller;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.auth.entity.Role;
import com.hnh6625.cinema.auth.entity.User;
import com.hnh6625.cinema.auth.repository.UserRepository;
import com.hnh6625.cinema.auth.service.TokenService;
import com.hnh6625.cinema.reservation.service.ShowtimeSeatInitializer;
import com.hnh6625.cinema.support.SqlFixtures;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
public class ShowtimeControllerIntegrationTest extends AbstractIntegrationTest {

    private static final int MOVIE_MINUTES = 120;
    private static final long CLEANING_MINUTES = 15;
    private static final Instant START = Instant.now().plus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TokenService tokenService;
    @Autowired private EntityManager entityManager;
    @Autowired private ShowtimeSeatInitializer seatInitializer;

    private SqlFixtures sqlFixtures;

    @BeforeEach
    void setUp() {
        sqlFixtures = new SqlFixtures(jdbcTemplate);
    }

    private String tokenFor(Role role) {
        User user = userRepository.save(new User("u@x.com", "+84901111111",
                passwordEncoder.encode("password123"), role, Instant.now()));
        return tokenService.createAccessToken(user);
    }

    private Long movieOf120Minutes() {
        Long movieId = sqlFixtures.insertMovie();
        jdbcTemplate.update("update movies set duration_minutes = ? where id = ?", MOVIE_MINUTES, movieId);
        return movieId;
    }

    private String showtimeJson(Long movieId, Long roomId, Instant start) {
        return """
                {"movieId":%d,"roomId":%d,"startTime":"%s","basePrice":90000,"vipSurcharge":20000}
                """.formatted(movieId, roomId, start);
    }

    private ResultActions createShowtime(String token, String body) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/showtimes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    private Long insertShowtimeAt(Long movieId, Long roomId, Instant start) {
        Instant end = start.plus(MOVIE_MINUTES, ChronoUnit.MINUTES);
        Instant blockedUntil = end.plus(CLEANING_MINUTES, ChronoUnit.MINUTES);
        return jdbcTemplate.queryForObject("""
            insert into showtimes (movie_id, room_id, start_time, end_time, blocked_until,
                                   base_price, vip_surcharge, version, created_at)
            values (?, ?, ?, ?, ?, 90000, 20000, 0, now())
            returning id
            """, Long.class, movieId, roomId,
                java.sql.Timestamp.from(start), java.sql.Timestamp.from(end), java.sql.Timestamp.from(blockedUntil));
    }

    private String updateJson(Instant start, long basePrice, long vipSurcharge, long version) {
        return """
            {"startTime":"%s","basePrice":%d,"vipSurcharge":%d,"version":%d}
            """.formatted(start, basePrice, vipSurcharge, version);
    }

    private ResultActions updateShowtime(String token, Long id, String body) throws Exception {
        MockHttpServletRequestBuilder request = put("/api/v1/showtimes/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    @Test
    void createShowtime_asAdmin_returns201AndCreatesOneAvailableSeatStatePerSeat() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        sqlFixtures.insertSeat(roomId, "A", 1);
        sqlFixtures.insertSeat(roomId, "A", 2);
        sqlFixtures.insertSeat(roomId, "A", 3);
        String token = tokenFor(Role.ADMIN);

        createShowtime(token, showtimeJson(movieId, roomId, START))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty());

        Integer available = jdbcTemplate.queryForObject("""
                select count(*) from showtime_seats ss
                join showtimes s on s.id = ss.showtime_id
                where s.room_id = ? and ss.status = 'AVAILABLE'
                """, Integer.class, roomId);
        Integer total = jdbcTemplate.queryForObject("""
                select count(*) from showtime_seats ss
                join showtimes s on s.id = ss.showtime_id
                where s.room_id = ?
                """, Integer.class, roomId);
        assertThat(available).isEqualTo(3);
        assertThat(total).isEqualTo(3);
    }

    @Test
    void createShowtime_backToBackWithAnotherShowtime_returns201() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        insertShowtimeAt(movieId, roomId, START);
        Instant exactlyWhenRoomIsFree = START.plus(MOVIE_MINUTES + CLEANING_MINUTES, ChronoUnit.MINUTES);
        String token = tokenFor(Role.ADMIN);

        createShowtime(token, showtimeJson(movieId, roomId, exactlyWhenRoomIsFree))
                .andExpect(status().isCreated());
    }

    // ---------- create: security ----------

    @Test
    void createShowtime_withoutToken_returns401() throws Exception {
        createShowtime(null, showtimeJson(1L, 1L, START))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createShowtime_asUser_returns403() throws Exception {
        String token = tokenFor(Role.USER);

        createShowtime(token, showtimeJson(1L, 1L, START))
                .andExpect(status().isForbidden());
    }

    @Test
    void createShowtime_withMissingMovieId_returns400() throws Exception {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        String token = tokenFor(Role.ADMIN);
        String body = """
                {"roomId":%d,"startTime":"%s","basePrice":90000,"vipSurcharge":20000}
                """.formatted(roomId, START);

        createShowtime(token, body).andExpect(status().isBadRequest());
    }

    @Test
    void createShowtime_withUnknownMovie_returns404() throws Exception {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        String token = tokenFor(Role.ADMIN);

        createShowtime(token, showtimeJson(999_999L, roomId, START))
                .andExpect(status().isNotFound());
    }

    @Test
    void createShowtime_withUnknownRoom_returns404() throws Exception {
        Long movieId = movieOf120Minutes();
        String token = tokenFor(Role.ADMIN);

        createShowtime(token, showtimeJson(movieId, 999_999L, START))
                .andExpect(status().isNotFound());
    }

    @Test
    void createShowtime_withEndedMovie_returns400() throws Exception {
        Long movieId = movieOf120Minutes();
        jdbcTemplate.update("update movies set status = 'ENDED' where id = ?", movieId);
        Long roomId = sqlFixtures.insertRoom("Room 1");
        String token = tokenFor(Role.ADMIN);

        createShowtime(token, showtimeJson(movieId, roomId, START))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createShowtime_startingInThePast_returns400() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        String token = tokenFor(Role.ADMIN);
        Instant yesterday = Instant.now().minus(1, ChronoUnit.DAYS);

        createShowtime(token, showtimeJson(movieId, roomId, yesterday))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createShowtime_overlappingAnotherShowtime_returns409() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        insertShowtimeAt(movieId, roomId, START);
        Instant duringTheFirst = START.plus(60, ChronoUnit.MINUTES);
        String token = tokenFor(Role.ADMIN);

        createShowtime(token, showtimeJson(movieId, roomId, duringTheFirst))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteMovie_whenItHasShowtimes_returns409AndMovieRemains() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        insertShowtimeAt(movieId, roomId, START);
        String token = tokenFor(Role.ADMIN);

        mockMvc.perform(delete("/api/v1/movies/" + movieId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        Integer remaining = jdbcTemplate.queryForObject(
                "select count(*) from movies where id = ?", Integer.class, movieId);
        assertThat(remaining).isEqualTo(1);
    }

    @Test
    void deleteRoom_whenItHasShowtimes_returns409AndRoomRemains() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        insertShowtimeAt(movieId, roomId, START);
        String token = tokenFor(Role.ADMIN);

        mockMvc.perform(delete("/api/v1/rooms/" + roomId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        Integer remaining = jdbcTemplate.queryForObject(
                "select count(*) from rooms where id = ?", Integer.class, roomId);
        assertThat(remaining).isEqualTo(1);
    }

    @Test
    void updateShowtime_asAdmin_changesPricesAndReturnsIncrementedVersion() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long id = insertShowtimeAt(movieId, roomId, START);
        String token = tokenFor(Role.ADMIN);

        updateShowtime(token, id, updateJson(START, 80000, 15000, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.basePrice").value(80000))
                .andExpect(jsonPath("$.vipSurcharge").value(15000))
                .andExpect(jsonPath("$.version").value(1));

        Long dbPrice = jdbcTemplate.queryForObject(
                "select base_price from showtimes where id = ?", Long.class, id);
        assertThat(dbPrice).isEqualTo(80000L);
    }

    @Test
    void updateShowtime_withNewStart_recalculatesEndAndBlockedUntil() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long id = insertShowtimeAt(movieId, roomId, START);
        Instant newStart = START.plus(5, ChronoUnit.HOURS);
        String token = tokenFor(Role.ADMIN);

        updateShowtime(token, id, updateJson(newStart, 90000, 20000, 0))
                .andExpect(status().isOk());

        Boolean consistent = jdbcTemplate.queryForObject("""
            select start_time = ?
               and end_time - start_time = interval '120 minutes'
               and blocked_until - end_time = interval '15 minutes'
            from showtimes where id = ?
            """, Boolean.class, java.sql.Timestamp.from(newStart), id);
        assertThat(consistent).isTrue();
    }

    @Test
    void updateShowtime_shiftedInsideItsOwnOldTime_returns200() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long id = insertShowtimeAt(movieId, roomId, START);
        Instant shifted = START.plus(30, ChronoUnit.MINUTES);
        String token = tokenFor(Role.ADMIN);

        updateShowtime(token, id, updateJson(shifted, 90000, 20000, 0))
                .andExpect(status().isOk());
    }

    @Test
    void updateShowtime_overlappingAnotherShowtime_returns409AndChangesNothing() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long id = insertShowtimeAt(movieId, roomId, START);
        Instant other = START.plus(5, ChronoUnit.HOURS);
        insertShowtimeAt(movieId, roomId, other);
        String token = tokenFor(Role.ADMIN);

        updateShowtime(token, id, updateJson(other, 80000, 15000, 0))
                .andExpect(status().isConflict());

        Long dbPrice = jdbcTemplate.queryForObject(
                "select base_price from showtimes where id = ?", Long.class, id);
        assertThat(dbPrice).isEqualTo(90000L);
    }

    @Test
    void updateShowtime_withStaleVersion_returns409AndChangesNothing() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long id = insertShowtimeAt(movieId, roomId, START);
        String token = tokenFor(Role.ADMIN);

        updateShowtime(token, id, updateJson(START, 80000, 15000, 5))
                .andExpect(status().isConflict());

        Long dbPrice = jdbcTemplate.queryForObject(
                "select base_price from showtimes where id = ?", Long.class, id);
        assertThat(dbPrice).isEqualTo(90000L);
    }

    @Test
    void updateShowtime_toTheDayBefore_returns400() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long id = insertShowtimeAt(movieId, roomId, START);
        String token = tokenFor(Role.ADMIN);

        updateShowtime(token, id, updateJson(Instant.now().minus(1, ChronoUnit.DAYS), 90000, 20000, 0))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateShowtime_withMissingVersion_returns400() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long id = insertShowtimeAt(movieId, roomId, START);
        String token = tokenFor(Role.ADMIN);
        String body = """
            {"startTime":"%s","basePrice":90000,"vipSurcharge":20000}
            """.formatted(START);

        updateShowtime(token, id, body).andExpect(status().isBadRequest());
    }

    @Test
    void updateShowtime_unknownId_returns404() throws Exception {
        String token = tokenFor(Role.ADMIN);

        updateShowtime(token, 999_999L, updateJson(START, 90000, 20000, 0))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateShowtime_withoutToken_returns401() throws Exception {
        updateShowtime(null, 1L, updateJson(START, 90000, 20000, 0))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateShowtime_asUser_returns403() throws Exception {
        String token = tokenFor(Role.USER);

        updateShowtime(token, 1L, updateJson(START, 90000, 20000, 0))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteShowtime_asAdmin_returns204AndItsSeatStatesAreGone() throws Exception {
        Long movieId = movieOf120Minutes();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        sqlFixtures.insertSeat(roomId, "A", 1);
        sqlFixtures.insertSeat(roomId, "A", 2);
        Long id = insertShowtimeAt(movieId, roomId, START);
        seatInitializer.initializeSeats(id, roomId);
        String token = tokenFor(Role.ADMIN);

        mockMvc.perform(delete("/api/v1/showtimes/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        entityManager.flush();
        Integer showtimes = jdbcTemplate.queryForObject(
                "select count(*) from showtimes where id = ?", Integer.class, id);
        Integer seatStates = jdbcTemplate.queryForObject(
                "select count(*) from showtime_seats where showtime_id = ?", Integer.class, id);
        assertThat(showtimes).isZero();
        assertThat(seatStates).isZero();
    }

    @Test
    void deleteShowtime_unknownId_returns404() throws Exception {
        String token = tokenFor(Role.ADMIN);

        mockMvc.perform(delete("/api/v1/showtimes/999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteShowtime_withoutToken_returns401() throws Exception {
        mockMvc.perform(delete("/api/v1/showtimes/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deleteShowtime_asUser_returns403() throws Exception {
        String token = tokenFor(Role.USER);

        mockMvc.perform(delete("/api/v1/showtimes/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
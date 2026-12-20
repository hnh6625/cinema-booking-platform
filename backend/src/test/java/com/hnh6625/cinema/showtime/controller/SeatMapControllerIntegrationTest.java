package com.hnh6625.cinema.showtime.controller;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.reservation.service.ShowtimeSeatInitializer;
import com.hnh6625.cinema.support.SqlFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
public class SeatMapControllerIntegrationTest extends AbstractIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ShowtimeSeatInitializer seatInitializer;

    private SqlFixtures fixtures;

    @BeforeEach
    void setUp() {
        fixtures = new SqlFixtures(jdbcTemplate);
    }

    private Long showtimeIn(Long roomId) {
        Long showtimeId = fixtures.insertShowtime(fixtures.insertMovie(), roomId, 18);
        seatInitializer.initializeSeats(showtimeId, roomId);
        return showtimeId;
    }

    private ResultActions seatMap(Long showtimeId) throws Exception {
        return mockMvc.perform(get("/api/v1/showtimes/" + showtimeId + "/seats"));
    }

    @Test
    void seatMap_isPublicAndShowsEachSeatWithItsDetails() throws Exception {
        Long roomId = fixtures.insertRoom("Room 1");
        Long seatId = fixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = showtimeIn(roomId);

        seatMap(showtimeId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showtimeId").value(showtimeId))
                .andExpect(jsonPath("$.seats.length()").value(1))
                .andExpect(jsonPath("$.seats[0].seatId").value(seatId))
                .andExpect(jsonPath("$.seats[0].row").value("A"))
                .andExpect(jsonPath("$.seats[0].number").value(1))
                .andExpect(jsonPath("$.seats[0].type").value("STANDARD"))
                .andExpect(jsonPath("$.seats[0].price").value(100000))
                .andExpect(jsonPath("$.seats[0].status").value("AVAILABLE"));
    }

    @Test
    void seatMap_addsTheVipSurchargeToVipSeats() throws Exception {
        Long roomId = fixtures.insertRoom("Room 1");
        fixtures.insertSeat(roomId, "A", 1);
        Long vip = fixtures.insertSeat(roomId, "A", 2);
        jdbcTemplate.update("update seats set seat_type = 'VIP' where id = ?", vip);
        Long showtimeId = showtimeIn(roomId);
        jdbcTemplate.update("update showtimes set vip_surcharge = 20000 where id = ?", showtimeId);

        seatMap(showtimeId)
                .andExpect(jsonPath("$.seats[0].price").value(100000))
                .andExpect(jsonPath("$.seats[1].type").value("VIP"))
                .andExpect(jsonPath("$.seats[1].price").value(120000));
    }

    @Test
    void seatMap_showsTheStoredStateOfEachSeat() throws Exception {
        Long roomId = fixtures.insertRoom("Room 1");
        Long held = fixtures.insertSeat(roomId, "A", 1);
        Long sold = fixtures.insertSeat(roomId, "A", 2);
        fixtures.insertSeat(roomId, "A", 3);
        Long showtimeId = showtimeIn(roomId);
        Long bookingId = fixtures.insertBooking(showtimeId, "PENDING");
        jdbcTemplate.update("""
                update showtime_seats set status = 'HELD', booking_id = ?
                where showtime_id = ? and seat_id = ?
                """, bookingId, showtimeId, held);
        jdbcTemplate.update("""
                update showtime_seats set status = 'SOLD', booking_id = ?
                where showtime_id = ? and seat_id = ?
                """, bookingId, showtimeId, sold);

        seatMap(showtimeId)
                .andExpect(jsonPath("$.seats[0].status").value("HELD"))
                .andExpect(jsonPath("$.seats[1].status").value("SOLD"))
                .andExpect(jsonPath("$.seats[2].status").value("AVAILABLE"));
    }

    @Test
    void seatMap_isSortedByRowThenNumber() throws Exception {
        Long roomId = fixtures.insertRoom("Room 1");
        fixtures.insertSeat(roomId, "B", 1);
        fixtures.insertSeat(roomId, "A", 2);
        fixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = showtimeIn(roomId);

        seatMap(showtimeId)
                .andExpect(jsonPath("$.seats[0].row").value("A"))
                .andExpect(jsonPath("$.seats[0].number").value(1))
                .andExpect(jsonPath("$.seats[1].row").value("A"))
                .andExpect(jsonPath("$.seats[1].number").value(2))
                .andExpect(jsonPath("$.seats[2].row").value("B"));
    }

    @Test
    void seatMap_doesNotExposeTheBookingBehindAHeldSeat() throws Exception {
        Long roomId = fixtures.insertRoom("Room 1");
        Long seatId = fixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = showtimeIn(roomId);
        Long bookingId = fixtures.insertBooking(showtimeId, "PENDING");
        jdbcTemplate.update("""
                update showtime_seats set status = 'HELD', booking_id = ?
                where showtime_id = ? and seat_id = ?
                """, bookingId, showtimeId, seatId);

        seatMap(showtimeId)
                .andExpect(jsonPath("$.seats[0].bookingId").doesNotExist())
                .andExpect(jsonPath("$.seats[0].booking_id").doesNotExist());
    }

    @Test
    void seatMap_withUnknownShowtime_returns404() throws Exception {
        seatMap(999_999L).andExpect(status().isNotFound());
    }

    @Test
    void seatMap_onlyOpensTheGetMethodToGuests() throws Exception {
        mockMvc.perform(post("/api/v1/showtimes/1/seats"))
                .andExpect(status().isUnauthorized());
    }
}
package com.hnh6625.cinema.reservation.service;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.reservation.dto.SeatState;
import com.hnh6625.cinema.support.SqlFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
public class ShowtimeSeatServiceIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private ShowtimeSeatInitializer showtimeSeatInitializer;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private SeatStateReader seatStateReader;

    private List<Long> seatIdsOf(Long showtimeId) {
        return jdbcTemplate.queryForList("select seat_id from showtime_seats where showtime_id = ?",
                Long.class, showtimeId);
    }

    private void markSeat(Long showtimeId, Long seatId, String status) {
        Long bookingId = sqlFixtures.insertBooking(showtimeId, "PENDING");
        jdbcTemplate.update("""
            update showtime_seats set status = ?, booking_id = ?
            where showtime_id = ? and seat_id = ?
            """, status, bookingId, showtimeId, seatId);
    }

    private SqlFixtures sqlFixtures;

    @BeforeEach
    void setUp() {
        sqlFixtures = new SqlFixtures(jdbcTemplate);
    }

    @Test
    void initializeSeats_createsOneAvailableRoomPerSeatOfTheRoom() {
        Long movieId = sqlFixtures.insertMovie();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatA1 = sqlFixtures.insertSeat(roomId, "A", 1);
        Long seatA2 = sqlFixtures.insertSeat(roomId, "A", 2);
        Long showtimeId = sqlFixtures.insertShowtime(movieId, roomId, 18);

        showtimeSeatInitializer.initializeSeats(showtimeId, roomId);

        assertThat(seatIdsOf(showtimeId)).containsExactlyInAnyOrder(seatA1,seatA2);
        Integer notAvailable = jdbcTemplate.queryForObject(
                "select count(*) from showtime_seats where showtime_id = ? and status <> 'AVAILABLE'",
                Integer.class, showtimeId
        );
        assertThat(notAvailable).isZero();
    }

    @Test
    void initializeSeats_ignoresSeatsOfOtherRooms() {
        Long movieId = sqlFixtures.insertMovie();
        Long roomId1 = sqlFixtures.insertRoom("Room 1");
        Long roomId2 = sqlFixtures.insertRoom("Room 2");
        Long seatA1 = sqlFixtures.insertSeat(roomId1, "A", 1);
        Long seatA2 = sqlFixtures.insertSeat(roomId2, "A", 2);
        Long showtimeId = sqlFixtures.insertShowtime(movieId, roomId1, 18);

        showtimeSeatInitializer.initializeSeats(showtimeId, roomId1);

        assertThat(seatIdsOf(showtimeId)).containsExactlyInAnyOrder(seatA1);
    }

    @Test
    void initializeSeats_givesEachShowtimeItsOwnRows() {
        Long movieId = sqlFixtures.insertMovie();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seat1 = sqlFixtures.insertSeat(roomId, "A", 1);
        Long seat2 = sqlFixtures.insertSeat(roomId, "A", 2);
        Long showtimeId1 = sqlFixtures.insertShowtime(movieId, roomId, 18);
        Long showtimeId2 = sqlFixtures.insertShowtime(movieId, roomId, 22);

        showtimeSeatInitializer.initializeSeats(showtimeId1,roomId);
        showtimeSeatInitializer.initializeSeats(showtimeId2,roomId);

        assertThat(seatIdsOf(showtimeId1))
                .containsExactlyInAnyOrder(seat1, seat2);
        assertThat(seatIdsOf(showtimeId2))
                .containsExactlyInAnyOrder(seat1, seat2);

    }

    @Test
    void findSeatStates_returnsEverySeatOfTheRoomWithItsDetails() {
        Long movieId = sqlFixtures.insertMovie();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long a1 = sqlFixtures.insertSeat(roomId, "A", 1);
        Long a2 = sqlFixtures.insertSeat(roomId, "A", 2);
        Long showtimeId = sqlFixtures.insertShowtime(movieId, roomId, 18);
        showtimeSeatInitializer.initializeSeats(showtimeId, roomId);

        List<SeatState> seats = seatStateReader.findSeatStates(showtimeId);

        assertThat(seats).containsExactly(
                new SeatState(a1, "A", 1, "STANDARD", "AVAILABLE"),
                new SeatState(a2, "A", 2, "STANDARD", "AVAILABLE"));
    }

    @Test
    void findSeatStates_isSortedByRowThenNumber() {
        Long movieId = sqlFixtures.insertMovie();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        sqlFixtures.insertSeat(roomId, "B", 1);
        sqlFixtures.insertSeat(roomId, "A", 2);
        sqlFixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = sqlFixtures.insertShowtime(movieId, roomId, 18);
        showtimeSeatInitializer.initializeSeats(showtimeId, roomId);

        List<SeatState> seats = seatStateReader.findSeatStates(showtimeId);

        assertThat(seats).extracting(seat -> seat.rowLabel() + seat.seatNumber())
                .containsExactly("A1", "A2", "B1");
    }

    @Test
    void findSeatStates_reflectsTheStoredStatus() {
        Long movieId = sqlFixtures.insertMovie();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long a1 = sqlFixtures.insertSeat(roomId, "A", 1);
        Long a2 = sqlFixtures.insertSeat(roomId, "A", 2);
        sqlFixtures.insertSeat(roomId, "A", 3);
        Long showtimeId = sqlFixtures.insertShowtime(movieId, roomId, 18);
        showtimeSeatInitializer.initializeSeats(showtimeId, roomId);
        markSeat(showtimeId, a1, "HELD");
        markSeat(showtimeId, a2, "SOLD");

        List<SeatState> seats = seatStateReader.findSeatStates(showtimeId);

        assertThat(seats).extracting(SeatState::status)
                .containsExactly("HELD", "SOLD", "AVAILABLE");
    }

    @Test
    void findSeatStates_ignoresOtherShowtimesOfTheSameRoom() {
        Long movieId = sqlFixtures.insertMovie();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long a1 = sqlFixtures.insertSeat(roomId, "A", 1);
        sqlFixtures.insertSeat(roomId, "A", 2);
        Long morning = sqlFixtures.insertShowtime(movieId, roomId, 10);
        Long evening = sqlFixtures.insertShowtime(movieId, roomId, 18);
        showtimeSeatInitializer.initializeSeats(morning, roomId);
        showtimeSeatInitializer.initializeSeats(evening, roomId);
        markSeat(morning, a1, "SOLD");

        List<SeatState> seats = seatStateReader.findSeatStates(evening);

        assertThat(seats).hasSize(2);
        assertThat(seats).extracting(SeatState::status).containsOnly("AVAILABLE");
    }

    @Test
    void findSeatStates_withUnknownShowtime_returnsEmptyList() {
        assertThat(seatStateReader.findSeatStates(999_999L)).isEmpty();
    }

    @Test
    void findSeatStates_reportsTheSeatType() {
        Long movieId = sqlFixtures.insertMovie();
        Long roomId = sqlFixtures.insertRoom("Room 1");
        sqlFixtures.insertSeat(roomId, "A", 1);
        Long vip = sqlFixtures.insertSeat(roomId, "A", 2);
        jdbcTemplate.update("update seats set seat_type = 'VIP' where id = ?", vip);
        Long showtimeId = sqlFixtures.insertShowtime(movieId, roomId, 18);
        showtimeSeatInitializer.initializeSeats(showtimeId, roomId);

        List<SeatState> seats = seatStateReader.findSeatStates(showtimeId);

        assertThat(seats).extracting(SeatState::seatType).containsExactly("STANDARD", "VIP");
    }
}

package com.hnh6625.cinema.migration;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.support.SqlFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
public class ShowtimeSeatTableMigrationTest extends AbstractIntegrationTest {
    @Autowired
    private JdbcTemplate jdbc;

    private SqlFixtures sqlFixtures;

    @BeforeEach
    void setUp() {
        sqlFixtures = new SqlFixtures(jdbc);
    }

    private void insertShowtimeSeat(Long showtimeId, Long seatId, String status, Long bookingId) {
        jdbc.update("""
                insert into showtime_seats (showtime_id, seat_id, status, booking_id)
                values (?, ?, ?, ?)
                """, showtimeId, seatId, status, bookingId);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    @Test
    void availableSeatWithoutBookingCanBeInserted() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = sqlFixtures.insertShowtime(sqlFixtures.insertMovie(), roomId, 18);

        insertShowtimeSeat(showtimeId,seatId, "AVAILABLE", null);

        assertThat(count("showtime_seats")).isEqualTo(1);
    }

    @Test
    void statusMustBeKnow() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A" , 1);
        Long showtimeId = sqlFixtures.insertShowtime(sqlFixtures.insertMovie(), roomId, 18);

        assertThatThrownBy(() -> insertShowtimeSeat(showtimeId,seatId, "BROKEN", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void availableSeatMustNotHaveBooking() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = sqlFixtures.insertShowtime(sqlFixtures.insertMovie(),roomId,18);
        Long bookingId = sqlFixtures.insertBooking(showtimeId, "PENDING");

        assertThatThrownBy(() -> insertShowtimeSeat(showtimeId, seatId, "AVAILABLE", bookingId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void heldSeatMustHaveBooking() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = sqlFixtures.insertShowtime(sqlFixtures.insertMovie(), roomId, 18);

        assertThatThrownBy(() -> insertShowtimeSeat(showtimeId, seatId, "HELD", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void heldSeatWithBookingIsAllowed() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = sqlFixtures.insertShowtime(sqlFixtures.insertMovie(), roomId, 18);
        Long bookingId = sqlFixtures.insertBooking(showtimeId, "PENDING");
        insertShowtimeSeat(showtimeId, seatId, "HELD", bookingId);

        assertThat(count("showtime_seats")).isEqualTo(1);
    }

    @Test
    void seatCanAppearOnlyPerShowtime() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = sqlFixtures.insertShowtime(sqlFixtures.insertMovie(), roomId, 18);

        insertShowtimeSeat(showtimeId, seatId, "AVAILABLE", null);

        assertThatThrownBy(() -> insertShowtimeSeat(showtimeId, seatId, "AVAILABLE", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameSeatIsAllowedInDifferentShowtimes() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A", 1);
        Long movieId = sqlFixtures.insertMovie();
        Long first = sqlFixtures.insertShowtime(movieId, roomId, 18);
        Long second = sqlFixtures.insertShowtime(movieId, roomId, 22);

        insertShowtimeSeat(first, seatId, "AVAILABLE", null);
        insertShowtimeSeat(second, seatId, "AVAILABLE", null);

        assertThat(count("showtime_seats")).isEqualTo(2);
    }

    @Test
    void deletingShowtimeRemovesItsSeatStates() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = sqlFixtures.insertShowtime(sqlFixtures.insertMovie(), roomId, 18);
        insertShowtimeSeat(showtimeId, seatId, "AVAILABLE", null);
        assertThat(count("showtime_seats")).isEqualTo(1);

        jdbc.update("delete from showtimes where id = ?", showtimeId);

        assertThat(count("showtime_seats")).isEqualTo(0);
    }

    @Test
    void seatUsedByAShowtimeCannotBeDeleted() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = sqlFixtures.insertShowtime(sqlFixtures.insertMovie(), roomId, 18);
        insertShowtimeSeat(showtimeId, seatId, "AVAILABLE", null);

        assertThatThrownBy(() -> jdbc.update("delete from seats where id = ?", seatId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void seatCannotPointToAMissingBooking() {
        Long roomId = sqlFixtures.insertRoom("Room 1");
        Long seatId = sqlFixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = sqlFixtures.insertShowtime(sqlFixtures.insertMovie(), roomId, 18);

        assertThatThrownBy(() -> insertShowtimeSeat(showtimeId, seatId, "HELD", 999_999_999L))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

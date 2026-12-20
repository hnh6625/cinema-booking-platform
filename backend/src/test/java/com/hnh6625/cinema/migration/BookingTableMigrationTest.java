package com.hnh6625.cinema.migration;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.support.SqlFixtures;
import org.junit.jupiter.api.BeforeEach;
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
public class BookingTableMigrationTest extends AbstractIntegrationTest {
    @Autowired
    private JdbcTemplate jdbc;

    private SqlFixtures fixtures;

    @BeforeEach
    void setUp() {
        fixtures = new SqlFixtures(jdbc);
    }

    private Long newShowtime() {
        Long roomId = fixtures.insertRoom("Room 1");
        return fixtures.insertShowtime(fixtures.insertMovie(), roomId, 18);
    }

    private void insertBookingRow(Long userId, Long showtimeId, String status, long totalAmount,
                                  String bookingCode, OffsetDateTime confirmedAt) {
        jdbc.update("""
                insert into bookings (user_id, showtime_id, status, total_amount, expires_at,
                                      booking_code, created_at, confirmed_at)
                values (?, ?, ?, ?, now() + interval '10 minutes', ?, now(), ?)
                """, userId, showtimeId, status, totalAmount, bookingCode, confirmedAt);
    }

    private void insertPlainBooking(Long userId, Long showtimeId, String status) {
        insertBookingRow(userId, showtimeId, status, 0, null, null);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private Long insertShowtimeSeat(Long showtimeId, Long seatId) {
        return jdbc.queryForObject("""
                insert into showtime_seats (showtime_id, seat_id, status, booking_id)
                values (?, ?, 'AVAILABLE', null)
                returning id
                """, Long.class, showtimeId, seatId);
    }

    private void insertBookingSeat(Long bookingId, Long showtimeSeatId, long price) {
        jdbc.update("""
                insert into booking_seats (booking_id, showtime_seat_id, price)
                values (?, ?, ?)
                """, bookingId, showtimeSeatId, price);
    }


    @Test
    void pendingBookingCanBeInserted() {
        insertPlainBooking(fixtures.insertUser(), newShowtime(), "PENDING");

        assertThat(count("bookings")).isEqualTo(1);
    }

    @Test
    void statusMustBeKnown() {
        Long userId = fixtures.insertUser();
        Long showtimeId = newShowtime();

        assertThatThrownBy(() -> insertPlainBooking(userId, showtimeId, "BROKEN"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void totalAmountMustNotBeNegative() {
        Long userId = fixtures.insertUser();
        Long showtimeId = newShowtime();

        assertThatThrownBy(() -> insertBookingRow(userId, showtimeId, "PENDING", -1, null, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void confirmedBookingMustHaveBookingCode() {
        Long userId = fixtures.insertUser();
        Long showtimeId = newShowtime();

        assertThatThrownBy(() -> insertBookingRow(userId, showtimeId, "CONFIRMED", 0, null,
                OffsetDateTime.now(ZoneOffset.UTC)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void confirmedBookingMustHaveConfirmedAt() {
        Long userId = fixtures.insertUser();
        Long showtimeId = newShowtime();

        assertThatThrownBy(() -> insertBookingRow(userId, showtimeId, "CONFIRMED", 0, "BK1", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void confirmedBookingWithCodeAndConfirmedAtIsAllowed() {
        insertBookingRow(fixtures.insertUser(), newShowtime(), "CONFIRMED", 0, "BK1",
                OffsetDateTime.now(ZoneOffset.UTC));

        assertThat(count("bookings")).isEqualTo(1);
    }

    @Test
    void userCannotHaveTwoPendingBookings() {
        Long userId = fixtures.insertUser();
        Long showtimeId = newShowtime();
        insertPlainBooking(userId, showtimeId, "PENDING");

        assertThatThrownBy(() -> insertPlainBooking(userId, showtimeId, "PENDING"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void userCanHaveOnePendingBookingNextToFinishedOnes() {
        Long userId = fixtures.insertUser();
        Long showtimeId = newShowtime();

        insertPlainBooking(userId, showtimeId, "EXPIRED");
        insertPlainBooking(userId, showtimeId, "EXPIRED");
        insertPlainBooking(userId, showtimeId, "RELEASED");
        insertPlainBooking(userId, showtimeId, "PENDING");

        assertThat(count("bookings")).isEqualTo(4);
    }

    @Test
    void differentUsersCanEachHaveAPendingBooking() {
        Long showtimeId = newShowtime();

        insertPlainBooking(fixtures.insertUser(), showtimeId, "PENDING");
        insertPlainBooking(fixtures.insertUser(), showtimeId, "PENDING");

        assertThat(count("bookings")).isEqualTo(2);
    }

    @Test
    void bookingCodeMustBeUnique() {
        Long showtimeId = newShowtime();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        insertBookingRow(fixtures.insertUser(), showtimeId, "CONFIRMED", 0, "BK1", now);
        Long otherUser = fixtures.insertUser();

        assertThatThrownBy(() -> insertBookingRow(otherUser, showtimeId, "CONFIRMED", 0, "BK1", now))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void manyBookingsWithoutCodeAreAllowed() {
        Long showtimeId = newShowtime();

        insertPlainBooking(fixtures.insertUser(), showtimeId, "PENDING");
        insertPlainBooking(fixtures.insertUser(), showtimeId, "PENDING");

        assertThat(count("bookings")).isEqualTo(2);
    }

    @Test
    void showtimeWithBookingCannotBeDeleted() {
        Long showtimeId = newShowtime();
        insertPlainBooking(fixtures.insertUser(), showtimeId, "PENDING");

        assertThatThrownBy(() -> jdbc.update("delete from showtimes where id = ?", showtimeId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---- booking_seats ----

    @Test
    void bookingSeatCanBeInserted() {
        Long roomId = fixtures.insertRoom("Room 1");
        Long seatId = fixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = fixtures.insertShowtime(fixtures.insertMovie(), roomId, 18);
        Long showtimeSeatId = insertShowtimeSeat(showtimeId, seatId);
        Long bookingId = fixtures.insertBooking(showtimeId, "PENDING");

        insertBookingSeat(bookingId, showtimeSeatId, 100000);

        assertThat(count("booking_seats")).isEqualTo(1);
    }

    @Test
    void priceMustNotBeNegative() {
        Long roomId = fixtures.insertRoom("Room 1");
        Long seatId = fixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = fixtures.insertShowtime(fixtures.insertMovie(), roomId, 18);
        Long showtimeSeatId = insertShowtimeSeat(showtimeId, seatId);
        Long bookingId = fixtures.insertBooking(showtimeId, "PENDING");

        assertThatThrownBy(() -> insertBookingSeat(bookingId, showtimeSeatId, -1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameSeatCannotAppearTwiceInOneBooking() {
        Long roomId = fixtures.insertRoom("Room 1");
        Long seatId = fixtures.insertSeat(roomId, "A", 1);
        Long showtimeId = fixtures.insertShowtime(fixtures.insertMovie(), roomId, 18);
        Long showtimeSeatId = insertShowtimeSeat(showtimeId, seatId);
        Long bookingId = fixtures.insertBooking(showtimeId, "PENDING");
        insertBookingSeat(bookingId, showtimeSeatId, 100000);

        assertThatThrownBy(() -> insertBookingSeat(bookingId, showtimeSeatId, 100000))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
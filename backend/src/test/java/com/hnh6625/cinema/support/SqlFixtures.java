package com.hnh6625.cinema.support;

import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

public class SqlFixtures {
    private final JdbcTemplate jdbc;

    public SqlFixtures(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Long insertMovie() {
        return jdbc.queryForObject("""
                insert into movies (title, description, duration_minutes, age_rating, status,
                                    version, created_at, updated_at)
                values ('Test movie', 'desc', 120, 'T13', 'NOW_SHOWING', 0, now(), now())
                returning id
                """, Long.class);
    }

    public Long insertRoom(String name) {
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

    public Long insertSeat(Long roomId, String rowLabel, int number) {
        return jdbc.queryForObject("""
                insert into seats (room_id, row_label, seat_number, seat_type)
                values (?, ?, ?, 'STANDARD')
                returning id
                """, Long.class, roomId, rowLabel, number);
    }

    public Long insertShowtime(Long movieId, Long roomId, int startHour) {
        return insertShowtime(movieId, roomId,
                OffsetDateTime.of(2026, 12, 1, startHour, 0, 0, 0, ZoneOffset.UTC).toInstant());
    }

    public Long insertShowtime(Long movieId, Long roomId, Instant startTime) {
        OffsetDateTime start = startTime.atOffset(ZoneOffset.UTC);
        return jdbc.queryForObject("""
            insert into showtimes (movie_id, room_id, start_time, end_time, blocked_until,
                                   base_price, vip_surcharge, version, created_at)
            values (?, ?, ?, ?, ?, 100000, 0, 0, now())
            returning id
            """, Long.class, movieId, roomId, start, start.plusHours(2),
                start.plusHours(2).plusMinutes(15));
    }

    private int userCounter = 0;
    private int bookingCounter = 0;

    public Long insertUser() {
        int n = ++userCounter;
        return jdbc.queryForObject("""
                insert into users (email, phone, password_hash, role, created_at)
                values (?, ?, 'hash', 'USER', now())
                returning id 
                """, Long.class, "user" + n + "@example.com", String.format("+8490%07d", n));
    }

    public Long insertBooking(Long userId, Long showtimeId, String status) {
        boolean confirmed = "CONFIRMED".equals(status);
        String bookingCode = confirmed ? "BK" + (++bookingCounter) : null;
        return jdbc.queryForObject("""
                insert into bookings (user_id, showtime_id, status, total_amount, expires_at,
                                      booking_code, created_at, confirmed_at)
                values (?, ?, ?, 0, now() + interval '10 minutes', ?, now(),
                        case when ? then now() end)
                returning id
                """, Long.class, userId, showtimeId, status, bookingCode, confirmed);
    }

    public Long insertBooking(Long showtimeId, String status) {
        return insertBooking(insertUser(), showtimeId, status);
    }
}
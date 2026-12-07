package com.hnh6625.cinema.reservation.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ShowtimeSeatService implements ShowtimeSeatInitializer{
    private final JdbcTemplate jdbcTemplate;

    public ShowtimeSeatService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }


    @Override
    public void initializeSeats(Long showtimeId, Long roomId) {
        jdbcTemplate.update("""
                insert into showtime_seats (showtime_id, seat_id, status)
                select ?, id, 'AVAILABLE'
                from seats 
                where room_id = ?
                """, showtimeId, roomId);
    }
}

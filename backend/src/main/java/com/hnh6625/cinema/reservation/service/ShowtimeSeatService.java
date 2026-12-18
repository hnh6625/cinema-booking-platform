package com.hnh6625.cinema.reservation.service;

import com.hnh6625.cinema.reservation.dto.SeatState;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ShowtimeSeatService implements ShowtimeSeatInitializer, SeatStateReader {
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

    @Override
    @Transactional(readOnly = true)
    public List<SeatState> findSeatStates(Long showtimeId) {
        return jdbcTemplate.query("""
                select s.id, s.row_label, s.seat_number, s.seat_type, ss.status 
                from seats s 
                join showtime_seats ss on ss.seat_id = s.id 
                where ss.showtime_id = ? 
                order by s.row_label, s.seat_number;
                """, (rs, rowNum) -> new SeatState(
                        rs.getLong("id"),
                        rs.getString("row_label"),
                        rs.getInt("seat_number"),
                        rs.getString("seat_type"),
                        rs.getString("status")
                ), showtimeId);
    }
}

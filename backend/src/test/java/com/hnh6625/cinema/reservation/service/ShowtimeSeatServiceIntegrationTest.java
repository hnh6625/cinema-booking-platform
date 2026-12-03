package com.hnh6625.cinema.reservation.service;

import com.hnh6625.cinema.AbstractIntegrationTest;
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

    private List<Long> seatIdsOf(Long showtimeId) {
        return jdbcTemplate.queryForList("select seat_id from showtime_seats where showtime_id = ?",
                Long.class, showtimeId);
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


}

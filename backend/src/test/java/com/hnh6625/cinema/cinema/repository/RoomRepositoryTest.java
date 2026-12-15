package com.hnh6625.cinema.cinema.repository;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.cinema.entity.Cinema;
import com.hnh6625.cinema.cinema.entity.Room;
import com.hnh6625.cinema.cinema.entity.Seat;
import com.hnh6625.cinema.cinema.entity.SeatType;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
public class RoomRepositoryTest extends AbstractIntegrationTest {
    @Autowired
    private CinemaRepository cinemaRepository;
    @Autowired
    private RoomRepository roomRepository;
    @Autowired
    private SeatRepository seatRepository;
    @Autowired
    private EntityManager entityManager;

    @Test
    void save_persistsNameAndCinemaAndStartsVersionAtZero() {
        Cinema cinema = cinemaRepository.save(new Cinema("CGV", "Vo Van Van"));
        Long roomId = roomRepository.save(new Room(cinema, "Room 1")).getId();
        entityManager.flush();
        entityManager.clear();

        Room found = roomRepository.findById(roomId).orElseThrow();

        assertThat(found.getName()).isEqualTo("Room 1");
        assertThat(found.getCinema().getId()).isEqualTo(cinema.getId());
        assertThat(found.getVersion()).isEqualTo(0L);
    }

    @Test
    void saveAll_seats_areCountedByRoom() {
        Cinema cinema = cinemaRepository.save(new Cinema("CGV", "Vo Van Van"));
        Room room = roomRepository.save(new Room(cinema, "Room 1"));
        seatRepository.saveAll(List.of(
                new Seat(room, "A", 1, SeatType.STANDARD),
                new Seat(room, "A", 2, SeatType.STANDARD),
                new Seat(room, "B", 1, SeatType.VIP)));
        entityManager.flush();

        assertThat(seatRepository.countByRoomId(room.getId())).isEqualTo(3);
    }

    @Test
    void deleteRoom_removesItsSeatsThroughDatabaseCascade() {
        Cinema cinema = cinemaRepository.save(new Cinema("CGV", "Vo Van Van"));
        Room room = roomRepository.save(new Room(cinema, "Room 1"));
        seatRepository.save(new Seat(room, "A", 1, SeatType.STANDARD));
        entityManager.flush();
        entityManager.clear();
        assertThat(seatRepository.countByRoomId(room.getId())).isEqualTo(1);

        roomRepository.delete(room);
        entityManager.flush();
        entityManager.clear();

        assertThat(seatRepository.countByRoomId(room.getId())).isEqualTo(0);
    }

    @Test
    void findIdsByCinemaId_returnsOnlyRoomsOfThatCinema() {
        Cinema cgv = cinemaRepository.save(new Cinema("CGV", "Vo Van Van"));
        Cinema lotte = cinemaRepository.save(new Cinema("Lotte", "Nguyen Van Linh"));
        Long r1 = roomRepository.save(new Room(cgv, "Room 1")).getId();
        Long r2 = roomRepository.save(new Room(cgv, "Room 2")).getId();
        roomRepository.save(new Room(lotte, "Room 1"));
        entityManager.flush();

        assertThat(roomRepository.findIdsByCinemaId(cgv.getId())).containsExactlyInAnyOrder(r1, r2);
    }

    @Test
    void findIdsByCinemaId_withNoRooms_returnsEmptyList() {
        Cinema cinema = cinemaRepository.save(new Cinema("CGV", "Vo Van Van"));
        entityManager.flush();

        assertThat(roomRepository.findIdsByCinemaId(cinema.getId())).isEmpty();
    }

    @Test
    void findAllWithCinemaByIdIn_returnsOnlyTheRequestedRooms() {
        Cinema cinema = cinemaRepository.save(new Cinema("CGV", "Vo Van Van"));
        Long r1 = roomRepository.save(new Room(cinema, "Room 1")).getId();
        Long r2 = roomRepository.save(new Room(cinema, "Room 2")).getId();
        roomRepository.save(new Room(cinema, "Room 3"));
        entityManager.flush();
        entityManager.clear();

        List<Room> rooms = roomRepository.findAllWithCinemaByIdIn(List.of(r1, r2));

        assertThat(rooms).extracting(Room::getId).containsExactlyInAnyOrder(r1, r2);
    }

    @Test
    void findAllWithCinemaByIdIn_loadsCinemasWithoutOneQueryPerRoom() {
        List<Long> ids = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            Cinema cinema = cinemaRepository.save(new Cinema("Cinema " + i, "Address " + i));
            ids.add(roomRepository.save(new Room(cinema, "Room 1")).getId());
        }
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        List<Room> rooms = roomRepository.findAllWithCinemaByIdIn(ids);
        rooms.forEach(room -> room.getCinema().getName());

        assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(1);
    }
}

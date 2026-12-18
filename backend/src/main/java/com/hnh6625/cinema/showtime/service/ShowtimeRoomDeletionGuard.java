package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.cinema.service.RoomDeletionGuard;
import com.hnh6625.cinema.showtime.exception.RoomHasShowtimesException;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import org.springframework.stereotype.Component;

@Component
public class ShowtimeRoomDeletionGuard implements RoomDeletionGuard {

    private final ShowtimeRepository showtimeRepository;

    public ShowtimeRoomDeletionGuard(ShowtimeRepository showtimeRepository) {
        this.showtimeRepository = showtimeRepository;
    }

    @Override
    public void assertCanDelete(Long roomId) {
        if (showtimeRepository.existsByRoomId(roomId)) {
            throw new RoomHasShowtimesException(roomId);
        }
    }
}
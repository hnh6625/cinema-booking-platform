package com.hnh6625.cinema.showtime.exception;

import com.hnh6625.cinema.common.exception.ConflictException;

public class RoomHasShowtimesException extends ConflictException {
    public RoomHasShowtimesException(Long roomId) {
        super("Room " + roomId + " cannot be deleted because it has showtimes");
    }
}

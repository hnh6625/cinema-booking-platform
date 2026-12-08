package com.hnh6625.cinema.showtime.exception;

import com.hnh6625.cinema.common.exception.ConflictException;

public class ShowtimeOverlapException extends ConflictException {
    public ShowtimeOverlapException() {
        super("The room is not free at that time (including the cleaning break).");
    }
}

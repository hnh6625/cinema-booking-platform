package com.hnh6625.cinema.showtime.exception;

import com.hnh6625.cinema.common.exception.ConflictException;

public class ShowtimeVersionConflictException extends ConflictException {
    public ShowtimeVersionConflictException() {
        super("The showtime was changed by someone else. Reload it and try again.");
    }
}

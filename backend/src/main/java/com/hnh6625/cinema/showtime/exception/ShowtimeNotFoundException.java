package com.hnh6625.cinema.showtime.exception;

import com.hnh6625.cinema.common.exception.NotFoundException;

public class ShowtimeNotFoundException extends NotFoundException {
    public ShowtimeNotFoundException(Long id) {
        super("Showtime %d was not found.".formatted(id));
    }
}

package com.hnh6625.cinema.showtime.exception;

import com.hnh6625.cinema.common.exception.InvalidRequestException;

public class MovieEndedException extends InvalidRequestException {
    public MovieEndedException(Long movieId) {
        super("Movie %d has ended and cannot be scheduled.".formatted(movieId));
    }
}

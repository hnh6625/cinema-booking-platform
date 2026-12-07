package com.hnh6625.cinema.showtime.exception;

import com.hnh6625.cinema.common.exception.ConflictException;

public class MovieHasShowtimesException extends ConflictException {
    public MovieHasShowtimesException(Long movieId) {
        super("Movie " + movieId + " cannot be deleted because it has showtimes");
    }
}

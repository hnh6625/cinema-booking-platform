package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.movie.service.MovieDeletionGuard;
import com.hnh6625.cinema.showtime.exception.MovieHasShowtimesException;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import org.springframework.stereotype.Component;

@Component
public class ShowtimeMovieDeletionGuard implements MovieDeletionGuard {

    private final ShowtimeRepository showtimeRepository;

    public ShowtimeMovieDeletionGuard(ShowtimeRepository showtimeRepository) {
        this.showtimeRepository = showtimeRepository;
    }

    @Override
    public void assertCanDelete(Long movieId) {
        if (showtimeRepository.existsByMovieId(movieId)) {
            throw new MovieHasShowtimesException(movieId);
        }
    }
}
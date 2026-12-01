package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.cinema.service.RoomLookup;
import com.hnh6625.cinema.movie.dto.MovieInfo;
import com.hnh6625.cinema.movie.service.MovieLookup;
import com.hnh6625.cinema.showtime.dto.ShowtimeRequest;
import com.hnh6625.cinema.showtime.dto.ShowtimeResponse;
import com.hnh6625.cinema.showtime.entity.Showtime;
import com.hnh6625.cinema.showtime.exception.MovieEndedException;
import com.hnh6625.cinema.showtime.exception.ShowtimeInPastException;
import com.hnh6625.cinema.showtime.exception.ShowtimeOverlapException;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Service
@Transactional
public class ShowtimeService {
    private static final Duration CLEANING_BUFFER = Duration.ofMinutes(15);

    private final ShowtimeRepository showtimeRepository;
    private final MovieLookup movieLookup;
    private final RoomLookup roomLookup;
    private final Clock clock;

    public ShowtimeService(ShowtimeRepository showtimeRepository, MovieLookup movieLookup,
                           RoomLookup roomLookup, Clock clock) {
        this.showtimeRepository = showtimeRepository;
        this.movieLookup = movieLookup;
        this.roomLookup = roomLookup;
        this.clock = clock;
    }

    public ShowtimeResponse create(ShowtimeRequest request) {
        MovieInfo movie = movieLookup.getMovieInfo(request.movieId());
        roomLookup.requireRoomExists(request.roomId());
        if (movie.ended()) {
            throw new MovieEndedException(request.movieId());
        }
        Instant now = clock.instant();
        if (request.startTime().isBefore(now)) {
            throw new ShowtimeInPastException();
        }
        Instant endTime = request.startTime().plus(Duration.ofMinutes(movie.durationMinutes()));
        Instant blockedUntil = endTime.plus(CLEANING_BUFFER);

        if (showtimeRepository.existsOverlapping(request.roomId(), request.startTime(), blockedUntil)) {
            throw new ShowtimeOverlapException();
        }

        Showtime saved = showtimeRepository.save(new Showtime(
                request.movieId(),
                request.roomId(),
                request.startTime(),
                endTime,
                blockedUntil,
                request.basePrice(),
                request.vipSurcharge(),
                now
        ));
        return ShowtimeResponse.from(saved);
    }
}
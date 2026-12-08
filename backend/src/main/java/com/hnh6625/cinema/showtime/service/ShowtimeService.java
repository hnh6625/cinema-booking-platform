package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.cinema.service.RoomLookup;
import com.hnh6625.cinema.movie.dto.MovieInfo;
import com.hnh6625.cinema.movie.service.MovieLookup;
import com.hnh6625.cinema.reservation.service.ShowtimeSeatInitializer;
import com.hnh6625.cinema.showtime.dto.ShowtimeRequest;
import com.hnh6625.cinema.showtime.dto.ShowtimeResponse;
import com.hnh6625.cinema.showtime.dto.ShowtimeUpdateRequest;
import com.hnh6625.cinema.showtime.entity.Showtime;
import com.hnh6625.cinema.showtime.exception.*;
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
    private final ShowtimeSeatInitializer seatInitializer;

    public ShowtimeService(ShowtimeRepository showtimeRepository, MovieLookup movieLookup,
                           RoomLookup roomLookup, Clock clock, ShowtimeSeatInitializer seatInitializer) {
        this.showtimeRepository = showtimeRepository;
        this.movieLookup = movieLookup;
        this.roomLookup = roomLookup;
        this.clock = clock;
        this.seatInitializer = seatInitializer;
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

        seatInitializer.initializeSeats(saved.getId(), saved.getRoomId());
        return ShowtimeResponse.from(saved);
    }

    public ShowtimeResponse update(Long id, ShowtimeUpdateRequest request) {
        Showtime showtime = showtimeRepository.findById(id).orElseThrow(() -> new ShowtimeNotFoundException(id));
        if(!request.version().equals(showtime.getVersion())) {
            throw new ShowtimeVersionConflictException();
        }
        if(!request.startTime().equals(showtime.getStartTime())) {
            reschedule(showtime,request.startTime());
        }
        showtime.changePrices(request.basePrice(),request.vipSurcharge());
        showtimeRepository.flush();
        return ShowtimeResponse.from(showtime);
    }

    public void reschedule(Showtime showtime, Instant newStart) {
        if(newStart.isBefore(clock.instant())) {
            throw new ShowtimeInPastException();
        }
        MovieInfo movie = movieLookup.getMovieInfo(showtime.getMovieId());
        Instant newEnd = newStart.plus(Duration.ofMinutes(movie.durationMinutes()));
        Instant newBlocketUntil = newEnd.plus(CLEANING_BUFFER);
        if (showtimeRepository.existsOverlappingExcluding(showtime.getRoomId(),newStart,newBlocketUntil, showtime.getId())) {
            throw new ShowtimeOverlapException();
        }
        showtime.reschedule(newStart, newEnd, newBlocketUntil);
    }

    public void delete(Long id ) {
        Showtime showtime = showtimeRepository.findById(id)
                .orElseThrow(() -> new ShowtimeNotFoundException(id));
        showtimeRepository.delete(showtime);
    }
}
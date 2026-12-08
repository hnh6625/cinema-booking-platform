package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.cinema.exception.RoomNotFoundException;
import com.hnh6625.cinema.cinema.service.RoomLookup;
import com.hnh6625.cinema.movie.dto.MovieInfo;
import com.hnh6625.cinema.movie.exception.MovieNotFoundException;
import com.hnh6625.cinema.movie.service.MovieLookup;
import com.hnh6625.cinema.reservation.service.ShowtimeSeatInitializer;
import com.hnh6625.cinema.showtime.dto.ShowtimeRequest;
import com.hnh6625.cinema.showtime.dto.ShowtimeResponse;
import com.hnh6625.cinema.showtime.dto.ShowtimeUpdateRequest;
import com.hnh6625.cinema.showtime.entity.Showtime;
import com.hnh6625.cinema.showtime.exception.*;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ShowtimeServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");
    private static final Instant START = Instant.parse("2026-12-01T18:00:00Z");

    @Mock
    private ShowtimeRepository showtimeRepository;
    @Mock
    private MovieLookup movieLookup;
    @Mock
    private RoomLookup roomLookup;
    @Mock
    private ShowtimeSeatInitializer seatInitializer;

    @Captor
    private ArgumentCaptor<Showtime> showtimeCaptor;

    private ShowtimeService service;

    @BeforeEach
    void setUp() {
        service = new ShowtimeService(showtimeRepository, movieLookup, roomLookup,
                Clock.fixed(NOW, ZoneOffset.UTC), seatInitializer);
    }

    private ShowtimeRequest request(Instant start) {
        return new ShowtimeRequest(1L, 2L, start, 100000L, 20000L);
    }

    private MovieInfo movie(boolean ended) {
        return new MovieInfo(1L, 120, ended);
    }

    private Showtime existingShowtime(Instant start) {
        Showtime showtime = new Showtime(1L, 2L, start, start.plus(Duration.ofMinutes(120)),
                start.plus(Duration.ofMinutes(135)), 100000L, 20000L, NOW.minusSeconds(3600));
        ReflectionTestUtils.setField(showtime, "id", 5L);
        ReflectionTestUtils.setField(showtime, "version", 3L);
        return showtime;
    }

    private ShowtimeUpdateRequest updateRequest(Instant start, long basePrice, long vipSurcharge, long version) {
        return new ShowtimeUpdateRequest(start, basePrice, vipSurcharge, version);
    }

    @Test
    void create_whenMovieMissing_throwsNotFoundBeforeCheckingRoom() {
        when(movieLookup.getMovieInfo(1L)).thenThrow(new MovieNotFoundException(1L));

        assertThatThrownBy(() -> service.create(request(START)))
                .isInstanceOf(MovieNotFoundException.class);

        verifyNoInteractions(roomLookup, showtimeRepository);
    }

    @Test
    void create_whenRoomMissing_throwsNotFoundAndSavesNothing() {
        when(movieLookup.getMovieInfo(1L)).thenReturn(movie(false));
        doThrow(new RoomNotFoundException(2L)).when(roomLookup).requireRoomExists(2L);

        assertThatThrownBy(() -> service.create(request(START)))
                .isInstanceOf(RoomNotFoundException.class);

        verifyNoInteractions(showtimeRepository);
    }

    @Test
    void create_whenMovieEnded_throwsAndSavesNothing() {
        when(movieLookup.getMovieInfo(1L)).thenReturn(movie(true));

        assertThatThrownBy(() -> service.create(request(START)))
                .isInstanceOf(MovieEndedException.class);

        verifyNoInteractions(showtimeRepository);
    }

    @Test
    void create_whenStartIsOneSecondInThePast_throwsAndSavesNothing() {
        when(movieLookup.getMovieInfo(1L)).thenReturn(movie(false));

        assertThatThrownBy(() -> service.create(request(NOW.minusSeconds(1))))
                .isInstanceOf(ShowtimeInPastException.class);

        verifyNoInteractions(showtimeRepository);
    }

    @Test
    void create_whenStartIsExactlyNow_isAccepted() {
        when(movieLookup.getMovieInfo(1L)).thenReturn(movie(false));
        when(showtimeRepository.save(any(Showtime.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(request(NOW));

        verify(showtimeRepository).save(any(Showtime.class));
    }

    @Test
    void create_whenRoomIsBusy_throwsConflictAndSavesNothing() {
        when(movieLookup.getMovieInfo(1L)).thenReturn(movie(false));
        when(showtimeRepository.existsOverlapping(2L, START,
                Instant.parse("2026-12-01T20:15:00Z"))).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(START)))
                .isInstanceOf(ShowtimeOverlapException.class);

        verify(showtimeRepository, never()).save(any());
    }

    @Test
    void create_withValidRequest_computesEndAndBlockedUntilAndSaves() {
        when(movieLookup.getMovieInfo(1L)).thenReturn(movie(false));
        when(showtimeRepository.save(any(Showtime.class))).thenAnswer(inv -> inv.getArgument(0));

        ShowtimeResponse response = service.create(request(START));

        verify(showtimeRepository).save(showtimeCaptor.capture());
        Showtime saved = showtimeCaptor.getValue();
        assertThat(saved.getMovieId()).isEqualTo(1L);
        assertThat(saved.getRoomId()).isEqualTo(2L);
        assertThat(saved.getStartTime()).isEqualTo(START);
        assertThat(saved.getEndTime()).isEqualTo(Instant.parse("2026-12-01T20:00:00Z"));
        assertThat(saved.getBlockedUntil()).isEqualTo(Instant.parse("2026-12-01T20:15:00Z"));
        assertThat(saved.getBasePrice()).isEqualTo(100000L);
        assertThat(saved.getVipSurcharge()).isEqualTo(20000L);
        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
        assertThat(response.endTime()).isEqualTo(Instant.parse("2026-12-01T20:00:00Z"));
        assertThat(response.blockedUntil()).isEqualTo(Instant.parse("2026-12-01T20:15:00Z"));
    }

    @Test
    void create_initializesSeatsOfTheRoomForTheSavedShowtime() {
        Long movieId = 1L;
        Long roomId = 2L;
        Instant end = START.plus(Duration.ofMinutes(120));
        Instant blockedUntil = end.plus(Duration.ofMinutes(15));

        when(movieLookup.getMovieInfo(movieId)).thenReturn(new MovieInfo(movieId, 120, false));
        when(showtimeRepository.existsOverlapping(roomId,START, blockedUntil)).thenReturn(false);

        Showtime saved = new Showtime(movieId, roomId, START, end, blockedUntil, 100_000L, 20_000L, NOW);
        ReflectionTestUtils.setField(saved, "id", 42L);
        when(showtimeRepository.save(any(Showtime.class))).thenReturn(saved);

        service.create(new ShowtimeRequest(movieId, roomId, START, 100_000L, 20_000L));

        verify(seatInitializer).initializeSeats(42L, roomId);
    }



    @Test
    void update_whenMissing_throwsNotFoundAndTouchesNothingElse() {
        when(showtimeRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(5L, updateRequest(START, 90000L, 10000L, 3L)))
                .isInstanceOf(ShowtimeNotFoundException.class);

        verifyNoInteractions(movieLookup);
        verify(showtimeRepository, never()).flush();
    }

    @Test
    void update_whenVersionIsStale_throwsConflictAndChangesNothing() {
        Showtime showtime = existingShowtime(START);
        when(showtimeRepository.findById(5L)).thenReturn(Optional.of(showtime));

        assertThatThrownBy(() -> service.update(5L, updateRequest(START.plusSeconds(3600), 90000L, 10000L, 2L)))
                .isInstanceOf(ShowtimeVersionConflictException.class);

        assertThat(showtime.getStartTime()).isEqualTo(START);
        assertThat(showtime.getBasePrice()).isEqualTo(100000L);
        verifyNoInteractions(movieLookup);
    }

    @Test
    void update_whenNewStartIsInThePast_throwsAndChangesNothing() {
        Showtime showtime = existingShowtime(START);
        when(showtimeRepository.findById(5L)).thenReturn(Optional.of(showtime));

        assertThatThrownBy(() -> service.update(5L, updateRequest(NOW.minusSeconds(1), 90000L, 10000L, 3L)))
                .isInstanceOf(ShowtimeInPastException.class);

        assertThat(showtime.getStartTime()).isEqualTo(START);
        verifyNoInteractions(movieLookup);
    }

    @Test
    void update_whenNewTimeOverlapsAnotherShowtime_throwsConflictAndChangesNothing() {
        Showtime showtime = existingShowtime(START);
        Instant newStart = START.plus(Duration.ofHours(4));
        when(showtimeRepository.findById(5L)).thenReturn(Optional.of(showtime));
        when(movieLookup.getMovieInfo(1L)).thenReturn(movie(false));
        when(showtimeRepository.existsOverlappingExcluding(
                2L, newStart, newStart.plus(Duration.ofMinutes(135)), 5L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(5L, updateRequest(newStart, 90000L, 10000L, 3L)))
                .isInstanceOf(ShowtimeOverlapException.class);

        assertThat(showtime.getStartTime()).isEqualTo(START);
        assertThat(showtime.getBasePrice()).isEqualTo(100000L);
    }

    @Test
    void update_withNewStart_recalculatesEndAndBlockedUntilAndChangesPrices() {
        Showtime showtime = existingShowtime(START);
        Instant newStart = START.plus(Duration.ofHours(3));
        when(showtimeRepository.findById(5L)).thenReturn(Optional.of(showtime));
        when(movieLookup.getMovieInfo(1L)).thenReturn(movie(false));
        when(showtimeRepository.existsOverlappingExcluding(
                2L, newStart, newStart.plus(Duration.ofMinutes(135)), 5L)).thenReturn(false);

        ShowtimeResponse response = service.update(5L, updateRequest(newStart, 90000L, 10000L, 3L));

        assertThat(showtime.getStartTime()).isEqualTo(newStart);
        assertThat(showtime.getEndTime()).isEqualTo(newStart.plus(Duration.ofMinutes(120)));
        assertThat(showtime.getBlockedUntil()).isEqualTo(newStart.plus(Duration.ofMinutes(135)));
        assertThat(showtime.getBasePrice()).isEqualTo(90000L);
        assertThat(showtime.getVipSurcharge()).isEqualTo(10000L);
        assertThat(response.startTime()).isEqualTo(newStart);
        verify(showtimeRepository, never()).save(any());
        verify(showtimeRepository).flush();
    }

    @Test
    void update_whenOnlyPricesChange_doesNotRecheckStartTimeOrOverlap() {
        Instant alreadyStarted = NOW.minus(Duration.ofDays(1));
        Showtime showtime = existingShowtime(alreadyStarted);
        when(showtimeRepository.findById(5L)).thenReturn(Optional.of(showtime));

        service.update(5L, updateRequest(alreadyStarted, 90000L, 10000L, 3L));

        assertThat(showtime.getBasePrice()).isEqualTo(90000L);
        assertThat(showtime.getVipSurcharge()).isEqualTo(10000L);
        verifyNoInteractions(movieLookup);
        verify(showtimeRepository, never()).existsOverlappingExcluding(any(), any(), any(), any());
    }

    @Test
    void delete_whenMissing_throwsNotFoundAndDeletesNothing() {
        when(showtimeRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(5L))
                .isInstanceOf(ShowtimeNotFoundException.class);

        verify(showtimeRepository, never()).delete(any(Showtime.class));
    }

    @Test
    void delete_whenExists_deletesIt() {
        Showtime showtime = existingShowtime(START);
        when(showtimeRepository.findById(5L)).thenReturn(Optional.of(showtime));

        service.delete(5L);

        verify(showtimeRepository).delete(showtime);
    }
}
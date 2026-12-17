package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.cinema.dto.RoomInfo;
import com.hnh6625.cinema.cinema.service.RoomLookup;
import com.hnh6625.cinema.common.exception.InvalidRequestException;
import com.hnh6625.cinema.common.web.PageResponse;
import com.hnh6625.cinema.movie.exception.MovieNotFoundException;
import com.hnh6625.cinema.movie.service.MovieLookup;
import com.hnh6625.cinema.showtime.dto.ShowtimeSummaryResponse;
import com.hnh6625.cinema.showtime.entity.Showtime;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ShowtimeQueryServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-20T00:00:00Z");
    private static final Instant START = Instant.parse("2026-12-21T00:00:00Z");

    @Mock
    private ShowtimeRepository showtimeRepository;
    @Mock
    private MovieLookup movieLookup;
    @Mock
    private RoomLookup roomLookup;
    @Captor
    private ArgumentCaptor<Collection<Long>> roomIdsCaptor;

    private ShowtimeQueryService service;

    @BeforeEach
    void setUp() {
        service = new ShowtimeQueryService(showtimeRepository, movieLookup, roomLookup,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private Showtime showtime(Long id, Long roomId) {
        Showtime showtime = new Showtime(1L, roomId, START, START.plusSeconds(7200),
                START.plusSeconds(8100), 90000L, 20000L, NOW);
        ReflectionTestUtils.setField(showtime, "id", id);
        return showtime;
    }

    private void repositoryReturns(Showtime... showtimes) {
        when(showtimeRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(showtimes), PageRequest.of(0, 20), showtimes.length));
    }

    @Test
    void list_withInvalidPage_throwsBeforeTouchingAnything() {
        assertThatThrownBy(() -> service.list(1L, null, null, -1, 20))
                .isInstanceOf(InvalidRequestException.class);

        verifyNoInteractions(movieLookup, showtimeRepository, roomLookup);
    }

    @Test
    void list_withUnknownMovie_propagatesNotFoundAndQueriesNothingElse() {
        when(movieLookup.getMovieInfo(1L)).thenThrow(new MovieNotFoundException(1L));

        assertThatThrownBy(() -> service.list(1L, null, null, 0, 20))
                .isInstanceOf(MovieNotFoundException.class);

        verifyNoInteractions(showtimeRepository, roomLookup);
    }

    @Test
    void list_withCinemaWithoutRooms_returnsEmptyPageWithoutQueryingShowtimes() {
        when(roomLookup.findRoomIdsByCinemaId(5L)).thenReturn(List.of());

        PageResponse<ShowtimeSummaryResponse> result = service.list(1L, null, 5L, 0, 20);

        assertThat(result.content()).isEmpty();
        assertThat(result.totalElements()).isZero();
        verifyNoInteractions(showtimeRepository);
    }

    @Test
    void list_mapsShowtimeAndRoomDetails() {
        repositoryReturns(showtime(7L, 10L));
        when(roomLookup.getRoomInfos(anyCollection()))
                .thenReturn(Map.of(10L, new RoomInfo(10L, "Room 1", 5L, "CGV")));

        PageResponse<ShowtimeSummaryResponse> result = service.list(1L, null, null, 0, 20);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content()).containsExactly(new ShowtimeSummaryResponse(
                7L, START, START.plusSeconds(7200), 90000L, 20000L, 10L, "Room 1", 5L, "CGV"));
    }

    @Test
    void list_asksRoomInfosOnceWithDistinctRoomIds() {
        repositoryReturns(showtime(7L, 10L), showtime(8L, 10L));
        when(roomLookup.getRoomInfos(anyCollection()))
                .thenReturn(Map.of(10L, new RoomInfo(10L, "Room 1", 5L, "CGV")));

        service.list(1L, null, null, 0, 20);

        verify(roomLookup, times(1)).getRoomInfos(roomIdsCaptor.capture());
        assertThat(roomIdsCaptor.getValue()).containsExactly(10L);
    }
}

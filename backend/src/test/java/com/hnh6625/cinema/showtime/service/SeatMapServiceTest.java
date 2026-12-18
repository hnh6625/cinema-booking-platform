package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.reservation.dto.SeatState;
import com.hnh6625.cinema.reservation.service.SeatStateReader;
import com.hnh6625.cinema.showtime.dto.SeatMapResponse;
import com.hnh6625.cinema.showtime.dto.SeatResponse;
import com.hnh6625.cinema.showtime.entity.Showtime;
import com.hnh6625.cinema.showtime.exception.ShowtimeNotFoundException;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class SeatMapServiceTest {
    private static final Instant START = Instant.parse("2026-12-21T10:00:00Z");

    @Mock
    private ShowtimeRepository showtimeRepository;
    @Mock
    private SeatStateReader seatStateReader;

    private SeatMapService service;

    @BeforeEach
    void setUp() {
        service = new SeatMapService(showtimeRepository, seatStateReader);
    }

    private void existingShowtime(Long id, long basePrice, long vipSurcharge) {
        Showtime showtime = new Showtime(1L, 10L, START, START.plusSeconds(7200),
                START.plusSeconds(8100), basePrice, vipSurcharge, START);
        ReflectionTestUtils.setField(showtime, "id", id);
        when(showtimeRepository.findById(id)).thenReturn(Optional.of(showtime));
    }

    @Test
    void getSeatMap_withUnknownShowtime_throwsNotFoundWithoutReadingSeats() {
        when(showtimeRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getSeatMap(7L))
                .isInstanceOf(ShowtimeNotFoundException.class);

        verifyNoInteractions(seatStateReader);
    }

    @Test
    void getSeatMap_pricesAStandardSeatAtTheBasePrice() {
        existingShowtime(7L, 90000L, 20000L);
        when(seatStateReader.findSeatStates(7L))
                .thenReturn(List.of(new SeatState(31L, "A", 1, "STANDARD", "AVAILABLE")));

        SeatMapResponse map = service.getSeatMap(7L);

        assertThat(map.seats()).extracting(SeatResponse::price).containsExactly(90000L);
    }

    @Test
    void getSeatMap_addsTheSurchargeToAVipSeat() {
        existingShowtime(7L, 90000L, 20000L);
        when(seatStateReader.findSeatStates(7L))
                .thenReturn(List.of(new SeatState(32L, "A", 2, "VIP", "AVAILABLE")));

        SeatMapResponse map = service.getSeatMap(7L);

        assertThat(map.seats()).extracting(SeatResponse::price).containsExactly(110000L);
    }

    @Test
    void getSeatMap_copiesSeatDetailsAndKeepsTheOrder() {
        existingShowtime(7L, 90000L, 20000L);
        when(seatStateReader.findSeatStates(7L)).thenReturn(List.of(
                new SeatState(31L, "A", 1, "STANDARD", "SOLD"),
                new SeatState(32L, "A", 2, "VIP", "HELD")));

        SeatMapResponse map = service.getSeatMap(7L);

        assertThat(map.showtimeId()).isEqualTo(7L);
        assertThat(map.seats()).containsExactly(
                new SeatResponse(31L, "A", 1, "STANDARD", 90000L, "SOLD"),
                new SeatResponse(32L, "A", 2, "VIP", 110000L, "HELD"));
    }

    @Test
    void getSeatMap_whenTheShowtimeHasNoSeats_returnsAnEmptyList() {
        existingShowtime(7L, 90000L, 20000L);
        when(seatStateReader.findSeatStates(7L)).thenReturn(List.of());

        assertThat(service.getSeatMap(7L).seats()).isEmpty();
    }
}
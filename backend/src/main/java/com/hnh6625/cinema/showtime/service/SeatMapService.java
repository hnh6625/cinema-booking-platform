package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.reservation.dto.SeatState;
import com.hnh6625.cinema.reservation.service.SeatStateReader;
import com.hnh6625.cinema.showtime.dto.SeatMapResponse;
import com.hnh6625.cinema.showtime.dto.SeatResponse;
import com.hnh6625.cinema.showtime.entity.Showtime;
import com.hnh6625.cinema.showtime.exception.ShowtimeNotFoundException;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class SeatMapService {
    private static final String VIP = "VIP";

    private ShowtimeRepository showtimeRepository;
    private SeatStateReader seatStateReader;

    public SeatMapService(ShowtimeRepository showtimeRepository, SeatStateReader seatStateReader) {
        this.showtimeRepository = showtimeRepository;
        this.seatStateReader = seatStateReader;
    }

    public SeatMapResponse getSeatMap(Long showtimeId) {
        Showtime showtime = showtimeRepository.findById(showtimeId)
                .orElseThrow(() -> new ShowtimeNotFoundException(showtimeId));
        List<SeatResponse> seats = seatStateReader.findSeatStates(showtimeId).stream()
                .map(state -> toResponse(state, showtime))
                .toList();
        return new SeatMapResponse(showtimeId, seats);
    }

    private SeatResponse toResponse(SeatState state, Showtime showtime) {
        long price = showtime.getBasePrice();
        if (VIP.equals(state.seatType())) {
            price += showtime.getVipSurcharge();
        }
        return new SeatResponse(
                state.seatId(),
                state.rowLabel(),
                state.seatNumber(),
                state.seatType(),
                price,
                state.status()
                );
    }
}
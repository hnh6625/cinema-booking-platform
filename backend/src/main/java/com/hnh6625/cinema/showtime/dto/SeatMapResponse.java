package com.hnh6625.cinema.showtime.dto;

import java.util.List;

public record SeatMapResponse(
        Long showtimeId,
        List<SeatResponse> seats) {
}
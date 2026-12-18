package com.hnh6625.cinema.showtime.controller;

import com.hnh6625.cinema.showtime.dto.SeatMapResponse;
import com.hnh6625.cinema.showtime.service.SeatMapService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/showtimes/{showtimeId}/seats")
public class SeatMapController {
    private final SeatMapService seatMapService;

    public SeatMapController(SeatMapService seatMapService) {
        this.seatMapService = seatMapService;
    }

    @GetMapping
    public SeatMapResponse get(@PathVariable Long showtimeId) {
        return seatMapService.getSeatMap(showtimeId);
    }
}
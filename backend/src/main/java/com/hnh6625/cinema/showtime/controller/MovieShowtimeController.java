package com.hnh6625.cinema.showtime.controller;

import com.hnh6625.cinema.common.web.PageResponse;
import com.hnh6625.cinema.showtime.dto.ShowtimeSummaryResponse;
import com.hnh6625.cinema.showtime.service.ShowtimeQueryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/movies/{movieId}/showtimes")
public class MovieShowtimeController {
    private final ShowtimeQueryService showtimeQueryService;

    public MovieShowtimeController(ShowtimeQueryService showtimeQueryService) {
        this.showtimeQueryService = showtimeQueryService;
    }

    @GetMapping
    public PageResponse<ShowtimeSummaryResponse> list(
            @PathVariable Long movieId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long cinemaId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return showtimeQueryService.list(movieId, date, cinemaId, page, size);
    }
}
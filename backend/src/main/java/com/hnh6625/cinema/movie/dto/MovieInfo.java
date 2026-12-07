package com.hnh6625.cinema.movie.dto;

public record MovieInfo(
        Long id,
        int durationMinutes,
        boolean ended
) {
}

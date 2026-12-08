package com.hnh6625.cinema.showtime.dto;

import com.hnh6625.cinema.showtime.entity.Showtime;

import java.time.Instant;

public record ShowtimeResponse(
        Long id,
        Long movieId,
        Long roomId,
        Instant startTime,
        Instant endTime,
        Instant blockedUntil,
        long basePrice,
        long vipSurcharge,
        Long version
) {
    public static ShowtimeResponse from(Showtime showtime) {
        return new ShowtimeResponse(
                showtime.getId(),
                showtime.getMovieId(),
                showtime.getRoomId(),
                showtime.getStartTime(),
                showtime.getEndTime(),
                showtime.getBlockedUntil(),
                showtime.getBasePrice(),
                showtime.getVipSurcharge(),
                showtime.getVersion()
        );
    }
}

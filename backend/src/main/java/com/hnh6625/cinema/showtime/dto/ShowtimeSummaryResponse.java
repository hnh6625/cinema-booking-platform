package com.hnh6625.cinema.showtime.dto;

import com.hnh6625.cinema.cinema.dto.RoomInfo;
import com.hnh6625.cinema.showtime.entity.Showtime;

import java.time.Instant;

public record ShowtimeSummaryResponse(
        Long id,
        Instant startTime,
        Instant endTime,
        long basePrice,
        long vipSurcharge,
        Long roomId,
        String roomName,
        Long cinemaId,
        String cinemaName) {
    public static ShowtimeSummaryResponse of(Showtime showtime, RoomInfo room) {
        return new ShowtimeSummaryResponse(
                showtime.getId(),
                showtime.getStartTime(),
                showtime.getEndTime(),
                showtime.getBasePrice(),
                showtime.getVipSurcharge(),
                room.roomId(),
                room.roomName(),
                room.cinemaId(),
                room.cinemaName()
        );
    }
}
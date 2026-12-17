package com.hnh6625.cinema.cinema.dto;

public record RoomInfo(
        Long roomId,
        String roomName,
        Long cinemaId,
        String cinemaName
) {
}

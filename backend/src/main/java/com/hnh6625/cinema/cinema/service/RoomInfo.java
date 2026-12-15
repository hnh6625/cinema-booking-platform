package com.hnh6625.cinema.cinema.service;

public record RoomInfo(
        Long roomId,
        String roomName,
        Long cinemaId,
        String cinemaName
) {
}

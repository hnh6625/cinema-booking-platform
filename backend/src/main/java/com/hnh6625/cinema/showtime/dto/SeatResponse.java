package com.hnh6625.cinema.showtime.dto;

public record SeatResponse(
        Long seatId,
        String row,
        int number,
        String type,
        long price,
        String status
) {
}
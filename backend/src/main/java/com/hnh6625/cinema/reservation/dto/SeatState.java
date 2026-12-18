package com.hnh6625.cinema.reservation.dto;

public record SeatState(
        Long seatId,
        String rowLabel,
        int seatNumber,
        String seatType,
        String status
) {
}

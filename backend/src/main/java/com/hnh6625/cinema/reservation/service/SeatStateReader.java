package com.hnh6625.cinema.reservation.service;

import com.hnh6625.cinema.reservation.dto.SeatState;

import java.util.List;

public interface SeatStateReader {
    List<SeatState> findSeatStates(Long showtimeId);
}
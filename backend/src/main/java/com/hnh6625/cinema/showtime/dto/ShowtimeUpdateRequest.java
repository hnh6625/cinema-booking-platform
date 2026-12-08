package com.hnh6625.cinema.showtime.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;

public record ShowtimeUpdateRequest(
        @NotNull Instant startTime,
        @NotNull @PositiveOrZero Long basePrice,
        @NotNull @PositiveOrZero Long vipSurcharge,
        @NotNull Long version
) {
}

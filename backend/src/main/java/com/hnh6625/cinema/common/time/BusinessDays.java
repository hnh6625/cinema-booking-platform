package com.hnh6625.cinema.common.time;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class BusinessDays {
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private BusinessDays() {
    }

    public record Range(Instant from, Instant to) {
    }

    public static Range of(LocalDate date) {
        Instant from = date.atStartOfDay(ZONE).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(ZONE).toInstant();
        return new Range(from, to);
    }
}
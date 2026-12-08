package com.hnh6625.cinema.showtime.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@Table(name = "showtimes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Showtime {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long movieId;
    private Long roomId;
    private Instant startTime;
    private Instant endTime;
    private Instant blockedUntil;
    private long basePrice;
    private long vipSurcharge;

    @Version
    private Long version;

    private Instant createdAt;

    public Showtime(Long movieId, Long roomId, Instant startTime, Instant endTime,
                    Instant blockedUntil, long basePrice, long vipSurcharge, Instant createdAt) {
        this.movieId = movieId;
        this.roomId = roomId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.blockedUntil = blockedUntil;
        this.basePrice = basePrice;
        this.vipSurcharge = vipSurcharge;
        this.createdAt = createdAt;
    }

    public void reschedule(Instant startTime, Instant endTime, Instant blockedUntil) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.blockedUntil = blockedUntil;
    }

    public void changePrices(long basePrice, long vipSurcharge) {
        this.basePrice = basePrice;
        this.vipSurcharge = vipSurcharge;
    }
}

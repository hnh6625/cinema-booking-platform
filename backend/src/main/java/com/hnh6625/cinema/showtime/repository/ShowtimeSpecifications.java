package com.hnh6625.cinema.showtime.repository;

import com.hnh6625.cinema.showtime.entity.Showtime;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.Collection;

public class ShowtimeSpecifications {
    private ShowtimeSpecifications() {}

    public static Specification<Showtime> forMovie(Long movieId) {
        return ((root, query, cb) -> cb.equal(root.get("movieId"), movieId));
    }

    public static Specification<Showtime> startsAfter(Instant moment) {
        return (root, query, cb) -> cb.greaterThan(root.<Instant>get("startTime"), moment);
    }

    public static Specification<Showtime> startsWithin(Instant from, Instant to) {
        return (root, query, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.<Instant>get("startTime"), from),
                cb.lessThan(root.<Instant>get("startTime"), to));
    }

    public static Specification<Showtime> inRooms(Collection<Long> roomIds) {
        return (root, query, cb) -> root.get("roomId").in(roomIds);
    }
}


package com.hnh6625.cinema.showtime.repository;

import com.hnh6625.cinema.showtime.entity.Showtime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long>, JpaSpecificationExecutor<Showtime> {
    boolean existsByMovieId(Long movieId);
    boolean existsByRoomId(Long roomId);

    @Query("select count(s) > 0 from Showtime s where s.roomId = :roomId and s.startTime < :blockedUntil and :start < s.blockedUntil")
    boolean existsOverlapping(@Param("roomId") Long roomId,
                              @Param("start") Instant start,
                              @Param("blockedUntil") Instant blockedUntil);

    @Query("select count(s) > 0 from Showtime s where s.roomId = :roomId and s.id <> :excludeId and s.startTime < :blockedUntil and :start < s.blockedUntil")
    boolean existsOverlappingExcluding(@Param("roomId") Long roomId,
                                       @Param("start") Instant start,
                                       @Param("blockedUntil") Instant blockedUntil,
                                       @Param("excludeId") Long excludeId);
}

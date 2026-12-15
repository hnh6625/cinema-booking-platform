package com.hnh6625.cinema.cinema.repository;

import com.hnh6625.cinema.cinema.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface RoomRepository extends JpaRepository<Room, Long> {
    boolean existsByCinemaIdAndName(Long cinemaId, String name);

    boolean existsByCinemaIdAndNameAndIdNot(Long cinemaId, String name, Long id);

    boolean existsByCinemaId(Long cinemaId);

    @Query("select r.id from Room r where r.cinema.id = :cinemaId")
    List<Long> findIdsByCinemaId(@Param("cinemaId") Long cinemaId);

    @Query("select r from Room r join fetch r.cinema where r.id in :ids")
    List<Room> findAllWithCinemaByIdIn(@Param("ids")Collection<Long> ids);
}

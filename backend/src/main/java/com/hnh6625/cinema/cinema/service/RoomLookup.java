package com.hnh6625.cinema.cinema.service;

import com.hnh6625.cinema.cinema.dto.RoomInfo;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface RoomLookup {
    void requireRoomExists(Long roomId);
    List<Long> findRoomIdsByCinemaId(Long cinemaId);
    Map<Long, RoomInfo> getRoomInfos(Collection<Long> roomIds);
}

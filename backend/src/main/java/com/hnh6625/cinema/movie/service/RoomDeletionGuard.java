package com.hnh6625.cinema.movie.service;

public interface RoomDeletionGuard {
    void assertCanDelete(Long roomId);
}

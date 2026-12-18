package com.hnh6625.cinema.cinema.service;

public interface RoomDeletionGuard {
    void assertCanDelete(Long roomId);
}

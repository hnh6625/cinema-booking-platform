package com.hnh6625.cinema.movie.service;

public interface MovieDeletionGuard {
    void assertCanDelete(Long movieId);
}

package com.hnh6625.cinema.movie.service;

import com.hnh6625.cinema.movie.dto.MovieInfo;

public interface MovieLookUp {
    MovieInfo getMovieInfo(Long movieId);
}

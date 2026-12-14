package com.hnh6625.cinema.movie.dto;

import com.hnh6625.cinema.movie.entity.AgeRating;
import com.hnh6625.cinema.movie.entity.Movie;
import com.hnh6625.cinema.movie.entity.MovieStatus;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

public record MovieSummaryResponse(
    Long id,
    String title,
    AgeRating ageRating,
    MovieStatus status,
    List<GenreResponse> genres
) {
        public static MovieSummaryResponse from(Movie movie) {
            List<GenreResponse> genres = movie.getGenres().stream()
                    .map(GenreResponse::from)
                    .sorted(Comparator.comparing(GenreResponse::name))
                    .toList();
            return new MovieSummaryResponse(
                    movie.getId(),
                    movie.getTitle(),
                    movie.getAgeRating(),
                    movie.getStatus(),
                    genres
            );
        }
}


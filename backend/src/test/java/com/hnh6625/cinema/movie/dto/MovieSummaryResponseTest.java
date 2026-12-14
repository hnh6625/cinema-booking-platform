package com.hnh6625.cinema.movie.dto;

import com.hnh6625.cinema.movie.entity.AgeRating;
import com.hnh6625.cinema.movie.entity.Genre;
import com.hnh6625.cinema.movie.entity.Movie;
import com.hnh6625.cinema.movie.entity.MovieStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

public class MovieSummaryResponseTest {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private Movie movieWith(Set<Genre> genres) {
        Movie movie = new Movie("Avengers", "desc", 120, AgeRating.T13,
                MovieStatus.NOW_SHOWING, genres, NOW);
        ReflectionTestUtils.setField(movie, "id", 7L);
        return movie;
    }

    @Test
    void from_copiesTheFieldsShownInTheList() {
        MovieSummaryResponse response = MovieSummaryResponse.from(movieWith(Set.of(new Genre("Action"))));

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.title()).isEqualTo("Avengers");
        assertThat(response.ageRating()).isEqualTo(AgeRating.T13);
        assertThat(response.status()).isEqualTo(MovieStatus.NOW_SHOWING);
    }

    @Test
    void from_sortsGenresByName() {
        Movie movie = movieWith(Set.of(
                new Genre("Drama"), new Genre("Comedy"), new Genre("Action"), new Genre("Horror")));

        MovieSummaryResponse response = MovieSummaryResponse.from(movie);

        assertThat(response.genres()).extracting(GenreResponse::name)
                .containsExactly("Action", "Comedy", "Drama", "Horror");
    }

    @Test
    void from_whenMovieHasNoGenres_returnsAnEmptyList() {
        MovieSummaryResponse response = MovieSummaryResponse.from(movieWith(Set.of()));

        assertThat(response.genres()).isEmpty();
    }
}
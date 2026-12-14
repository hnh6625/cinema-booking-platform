package com.hnh6625.cinema.movie.controller;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.movie.entity.AgeRating;
import com.hnh6625.cinema.movie.entity.Genre;
import com.hnh6625.cinema.movie.entity.Movie;
import com.hnh6625.cinema.movie.entity.MovieStatus;
import com.hnh6625.cinema.movie.repository.GenreRepository;
import com.hnh6625.cinema.movie.repository.MovieRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class MovieListLazyLoadingIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MovieRepository movieRepository;
    @Autowired
    private GenreRepository genreRepository;

    @AfterEach
    void cleanUp() {
        movieRepository.deleteAll();
        genreRepository.deleteAll();
    }

    @Test
    void listMovies_loadsGenresInsideTheServiceTransaction() throws Exception {
        Genre action = genreRepository.save(new Genre("Action"));
        movieRepository.save(new Movie("Avengers", "Hero movie", 120, AgeRating.T13,
                MovieStatus.NOW_SHOWING, Set.of(action), Instant.now()));

        mockMvc.perform(get("/api/v1/movies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].genres[0].name").value("Action"));
    }
}
package com.hnh6625.cinema.movie.service;

import com.hnh6625.cinema.common.exception.InvalidRequestException;
import com.hnh6625.cinema.common.web.PageParams;
import com.hnh6625.cinema.common.web.PageResponse;
import com.hnh6625.cinema.movie.dto.MovieInfo;
import com.hnh6625.cinema.movie.dto.MovieRequest;
import com.hnh6625.cinema.movie.dto.MovieResponse;
import com.hnh6625.cinema.movie.dto.MovieSummaryResponse;
import com.hnh6625.cinema.movie.entity.Genre;
import com.hnh6625.cinema.movie.entity.Movie;
import com.hnh6625.cinema.movie.entity.MovieStatus;
import com.hnh6625.cinema.movie.exception.MovieNotFoundException;
import com.hnh6625.cinema.movie.exception.UnknownGenreException;
import com.hnh6625.cinema.movie.repository.GenreRepository;
import com.hnh6625.cinema.movie.repository.MovieRepository;
import com.hnh6625.cinema.movie.repository.MovieSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class MovieService implements MovieLookup {

    private static final Sort LIST_SORT = Sort.by("title").and(Sort.by("id"));
    private static final int MAX_SEARCH_LENGTH = 255;

    private final MovieRepository movieRepository;
    private final GenreRepository genreRepository;
    private final Clock clock;
    private final List<MovieDeletionGuard> deletionGuards;

    public MovieService(MovieRepository movieRepository, GenreRepository genreRepository, Clock clock, List<MovieDeletionGuard> deletionGuards) {
        this.movieRepository = movieRepository;
        this.genreRepository = genreRepository;
        this.clock = clock;
        this.deletionGuards = deletionGuards;
    }

    public MovieResponse create(MovieRequest request) {
        Set<Genre> genres = loadGenres(request.genreIds());
        Movie movie = new Movie(
                request.title().trim(),
                request.description(),
                request.durationMinutes(),
                request.ageRating(),
                request.status(),
                genres,
                clock.instant());
        return MovieResponse.from(movieRepository.save(movie));
    }

    public MovieResponse update(Long id, MovieRequest request) {
        Movie movie = findMovie(id);
        Set<Genre> genres = loadGenres(request.genreIds());
        movie.update(
                request.title().trim(),
                request.description(),
                request.durationMinutes(),
                request.ageRating(),
                request.status(),
                genres,
                clock.instant()
        );
        return MovieResponse.from(movie);
    }

    public void delete(Long id) {
        Movie movie = findMovie(id);
        deletionGuards.forEach(guard -> guard.assertCanDelete(id));
        movieRepository.delete(movie);
    }

    private Movie findMovie(Long id) {
        return movieRepository.findById(id).orElseThrow(() -> new MovieNotFoundException(id));

    }

    private Set<Genre> loadGenres(Set<Long> genreIds) {
        List<Genre> genres = genreRepository.findAllById(genreIds);
        if (genres.size() < genreIds.size()) {
            throw new UnknownGenreException();
        }
        return new HashSet<>(genres);
    }

    @Transactional(readOnly = true)
    public MovieInfo getMovieInfo(Long movieId) {
        Movie movie = findMovie(movieId);

        return new MovieInfo(
                movie.getId(),
                movie.getDurationMinutes(),
                movie.getStatus() == MovieStatus.ENDED
        );
    }

    @Transactional(readOnly = true)
    public MovieResponse get(Long id) {
        return MovieResponse.from(findMovie(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<MovieSummaryResponse> list(MovieStatus status, Long genreId,
                                                   String title, int page, int size) {
        PageParams params = PageParams.of(page, size);
        String text = title == null ? "" : title.trim();
        if (text.length() > MAX_SEARCH_LENGTH) {
            throw new InvalidRequestException("Search text must not exceed \" + MAX_SEARCH_LENGTH + \" characters.");
        }

        Specification<Movie> spec = MovieSpecifications.statusIn(statusesFor(status));
        if (genreId != null) {
            spec = spec.and(MovieSpecifications.hasGenre(genreId));
        }
        if (!text.isEmpty()) {
            spec = spec.and(MovieSpecifications.titleContains(text));
        }

        Page<Movie> result = movieRepository.findAll(spec, params.toPageable(LIST_SORT));
        return PageResponse.from(result.map(MovieSummaryResponse::from));
    }

    private static List<MovieStatus> statusesFor(MovieStatus status) {
        if (status == null) {
            return List.of(MovieStatus.NOW_SHOWING, MovieStatus.COMING_SOON);
        }
        return List.of(status);
    }
}

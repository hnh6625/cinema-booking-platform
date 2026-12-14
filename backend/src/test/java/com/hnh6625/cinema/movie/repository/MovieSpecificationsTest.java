package com.hnh6625.cinema.movie.repository;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.movie.entity.AgeRating;
import com.hnh6625.cinema.movie.entity.Genre;
import com.hnh6625.cinema.movie.entity.Movie;
import com.hnh6625.cinema.movie.entity.MovieStatus;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
public class MovieSpecificationsTest extends AbstractIntegrationTest {
    @Autowired
    private MovieRepository movieRepository;
    @Autowired
    private GenreRepository genreRepository;
    @Autowired
    private EntityManager entityManager;

    private Movie saveMovie(String title, MovieStatus status, Genre... genres) {
        return movieRepository.save(new Movie(title, "desc", 120, AgeRating.T13,
                status, Set.of(genres), Instant.now()));
    }

    private List<String> titlesOf(Specification<Movie> spec) {
        entityManager.flush();
        entityManager.clear();
        return movieRepository.findAll(spec, Sort.by("title")).stream()
                .map(Movie::getTitle)
                .toList();
    }

    @Test
    void statusIn_returnsOnlyMoviesWithThoseStatuses() {
        saveMovie("A", MovieStatus.NOW_SHOWING);
        saveMovie("B", MovieStatus.COMING_SOON);
        saveMovie("C", MovieStatus.ENDED);

        assertThat(titlesOf(MovieSpecifications.statusIn(
                List.of(MovieStatus.NOW_SHOWING, MovieStatus.COMING_SOON))))
                .containsExactly("A", "B");
    }

    @Test
    void hasGenre_returnsOnlyMoviesWithThatGenre_eachOnce() {
        Genre action = genreRepository.save(new Genre("Action"));
        Genre comedy = genreRepository.save(new Genre("Comedy"));
        saveMovie("A", MovieStatus.NOW_SHOWING, action);
        saveMovie("B", MovieStatus.NOW_SHOWING, comedy);
        saveMovie("C", MovieStatus.NOW_SHOWING, action, comedy);

        assertThat(titlesOf(MovieSpecifications.hasGenre(action.getId())))
                .containsExactly("A", "C");
    }

    @Test
    void titleContains_isCaseInsensitiveAndMatchesAnyPart() {
        saveMovie("Avengers", MovieStatus.NOW_SHOWING);
        saveMovie("Batman", MovieStatus.NOW_SHOWING);

        assertThat(titlesOf(MovieSpecifications.titleContains("VEN"))).containsExactly("Avengers");
    }

    @Test
    void titleContains_treatsPercentAsAPlainCharacter() {
        saveMovie("100% Wolf", MovieStatus.NOW_SHOWING);
        saveMovie("Avengers", MovieStatus.NOW_SHOWING);

        assertThat(titlesOf(MovieSpecifications.titleContains("%"))).containsExactly("100% Wolf");
    }

    @Test
    void titleContains_treatsUnderscoreAsAPlainCharacter() {
        saveMovie("A_B", MovieStatus.NOW_SHOWING);
        saveMovie("AXB", MovieStatus.NOW_SHOWING);

        assertThat(titlesOf(MovieSpecifications.titleContains("A_B"))).containsExactly("A_B");
    }

    @Test
    void combinedFilters_returnOnlyMoviesMatchingAll() {
        Genre action = genreRepository.save(new Genre("Action"));
        saveMovie("Avengers", MovieStatus.NOW_SHOWING, action);
        saveMovie("Avatar", MovieStatus.COMING_SOON, action);
        saveMovie("Avocado", MovieStatus.NOW_SHOWING);

        Specification<Movie> spec = MovieSpecifications.statusIn(List.of(MovieStatus.NOW_SHOWING))
                .and(MovieSpecifications.hasGenre(action.getId()))
                .and(MovieSpecifications.titleContains("av"));

        assertThat(titlesOf(spec)).containsExactly("Avengers");
    }

    @Test
    void paging_withGenreFilter_countsMoviesNotRows() {
        Genre action = genreRepository.save(new Genre("Action"));
        Genre comedy = genreRepository.save(new Genre("Comedy"));
        saveMovie("A", MovieStatus.NOW_SHOWING, action, comedy);
        saveMovie("B", MovieStatus.NOW_SHOWING, action);
        saveMovie("C", MovieStatus.NOW_SHOWING, action);
        entityManager.flush();
        entityManager.clear();

        Page<Movie> page = movieRepository.findAll(MovieSpecifications.hasGenre(action.getId()),
                PageRequest.of(0, 2, Sort.by("title").and(Sort.by("id"))));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Movie::getTitle).containsExactly("A", "B");
    }

    @Test
    void loadingGenresOfAPage_doesNotRunOneQueryPerMovie() {
        Genre action = genreRepository.save(new Genre("Action"));
        Genre comedy = genreRepository.save(new Genre("Comedy"));
        for (int i = 1; i <= 5; i++) {
            saveMovie("Movie " + i, MovieStatus.NOW_SHOWING, action, comedy);
        }
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        Page<Movie> page = movieRepository.findAll(
                MovieSpecifications.statusIn(List.of(MovieStatus.NOW_SHOWING)),
                PageRequest.of(0, 5, Sort.by("title").and(Sort.by("id"))));
        page.getContent().forEach(movie -> movie.getGenres().size());

        assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(3);
    }
}
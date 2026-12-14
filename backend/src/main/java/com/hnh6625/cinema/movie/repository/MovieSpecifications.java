package com.hnh6625.cinema.movie.repository;

import com.hnh6625.cinema.movie.entity.Movie;
import com.hnh6625.cinema.movie.entity.MovieStatus;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collection;
import java.util.Locale;

public class MovieSpecifications {
    private MovieSpecifications() {
    }

    public static Specification<Movie> statusIn(Collection<MovieStatus> statuses) {
        return (root, query, cb) -> root.get("status").in(statuses); // TODO
    }

    public static Specification<Movie> hasGenre(Long genreId) {
        return (root, query, cb) -> cb.equal(root.join("genres").get("id"), genreId);
    }

    public static Specification<Movie> titleContains(String text) {
        String pattern = "%" + escapeLike(text.toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.<String>get("title")), pattern, '\\');
    }

    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}


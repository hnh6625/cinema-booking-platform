package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.showtime.exception.MovieHasShowtimesException;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShowtimeMovieDeletionGuardTest {

    @Mock
    private ShowtimeRepository showtimeRepository;

    @Test
    void assertCanDelete_throwsConflict_whenMovieHasShowtimes() {
        when(showtimeRepository.existsByMovieId(5L)).thenReturn(true);
        ShowtimeMovieDeletionGuard guard = new ShowtimeMovieDeletionGuard(showtimeRepository);

        assertThatThrownBy(() -> guard.assertCanDelete(5L))
                .isInstanceOf(MovieHasShowtimesException.class);
    }

    @Test
    void assertCanDelete_doesNothing_whenMovieHasNoShowtimes() {
        when(showtimeRepository.existsByMovieId(5L)).thenReturn(false);
        ShowtimeMovieDeletionGuard guard = new ShowtimeMovieDeletionGuard(showtimeRepository);

        assertThatCode(() -> guard.assertCanDelete(5L)).doesNotThrowAnyException();
    }
}
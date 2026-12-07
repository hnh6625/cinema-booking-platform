package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.showtime.exception.RoomHasShowtimesException;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShowtimeRoomDeletionGuardTest {

    @Mock
    private ShowtimeRepository showtimeRepository;

    @Test
    void assertCanDelete_throwsConflict_whenRoomHasShowtimes() {
        when(showtimeRepository.existsByRoomId(5L)).thenReturn(true);
        ShowtimeRoomDeletionGuard guard = new ShowtimeRoomDeletionGuard(showtimeRepository);

        assertThatThrownBy(() -> guard.assertCanDelete(5L))
                .isInstanceOf(RoomHasShowtimesException.class);
    }

    @Test
    void assertCanDelete_doesNothing_whenRoomHasNoShowtimes() {
        when(showtimeRepository.existsByRoomId(5L)).thenReturn(false);
        ShowtimeRoomDeletionGuard guard = new ShowtimeRoomDeletionGuard(showtimeRepository);

        assertThatCode(() -> guard.assertCanDelete(5L)).doesNotThrowAnyException();
    }
}
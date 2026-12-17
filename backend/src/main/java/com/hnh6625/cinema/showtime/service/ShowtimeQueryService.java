package com.hnh6625.cinema.showtime.service;

import com.hnh6625.cinema.cinema.dto.RoomInfo;
import com.hnh6625.cinema.cinema.service.RoomLookup;
import com.hnh6625.cinema.common.time.BusinessDays;
import com.hnh6625.cinema.common.web.PageParams;
import com.hnh6625.cinema.common.web.PageResponse;
import com.hnh6625.cinema.movie.service.MovieLookup;
import com.hnh6625.cinema.showtime.dto.ShowtimeSummaryResponse;
import com.hnh6625.cinema.showtime.entity.Showtime;
import com.hnh6625.cinema.showtime.repository.ShowtimeRepository;
import com.hnh6625.cinema.showtime.repository.ShowtimeSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ShowtimeQueryService {
    private static final Sort SORT = Sort.by("startTime").and(Sort.by("id"));

    private final ShowtimeRepository showtimeRepository;
    private final MovieLookup movieLookup;
    private final RoomLookup roomLookup;
    private final Clock clock;

    public ShowtimeQueryService(ShowtimeRepository showtimeRepository, MovieLookup movieLookup,
                                RoomLookup roomLookup, Clock clock) {
        this.showtimeRepository = showtimeRepository;
        this.movieLookup = movieLookup;
        this.roomLookup = roomLookup;
        this.clock = clock;
    }
    public PageResponse<ShowtimeSummaryResponse> list(Long movieId, LocalDate date, Long cinemaId, int page, int size) {
        PageParams params = PageParams.of(page, size);
        movieLookup.getMovieInfo(movieId);

        Specification<Showtime> spec = ShowtimeSpecifications.forMovie(movieId)
                .and(ShowtimeSpecifications.startsAfter(clock.instant()));
        if (date != null) {
            BusinessDays.Range day = BusinessDays.of(date);
            spec = spec.and(ShowtimeSpecifications.startsWithin(day.from(), day.to()));
        }
        if (cinemaId != null) {
            List<Long> cinemaRoomIds = roomLookup.findRoomIdsByCinemaId(cinemaId);
            if (cinemaRoomIds.isEmpty()) {
                return emptyPage(params);
            }
            spec = spec.and(ShowtimeSpecifications.inRooms(cinemaRoomIds));
        }

        Page<Showtime> showtimes = showtimeRepository.findAll(spec, params.toPageable(SORT));

        List<Long> pageRoomIds = showtimes.stream().map(Showtime::getRoomId).distinct().toList();
        Map<Long, RoomInfo> rooms = roomLookup.getRoomInfos(pageRoomIds);

        return PageResponse.from(showtimes.map(
                showtime -> ShowtimeSummaryResponse.of(showtime, roomOf(rooms, showtime.getRoomId()))));
    }

    private RoomInfo roomOf(Map<Long, RoomInfo> rooms, Long roomId) {
        RoomInfo room = rooms.get(roomId);
        if (room == null) {
            throw new IllegalStateException("Room " + roomId + " of a showtime does not exist.");
        }
        return room;
    }

    private PageResponse<ShowtimeSummaryResponse> emptyPage(PageParams params) {
        Pageable pageable = params.toPageable(SORT);
        return PageResponse.from(new PageImpl<>(List.<ShowtimeSummaryResponse>of(), pageable, 0));
    }

}

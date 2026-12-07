CREATE TABLE showtime_seats (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY ,
    showtime_id BIGINT NOT NULL REFERENCES showtimes(id) ON DELETE CASCADE ,
    seat_id BIGINT NOT NULL REFERENCES seats(id),
    status VARCHAR(20) NOT NULL ,
    booking_id BIGINT,
    CONSTRAINT uq_showtime_seats_showtime_seat UNIQUE (showtime_id, seat_id),
    CONSTRAINT ck_showtime_seats_status CHECK (status IN ('AVAILABLE', 'HELD', 'SOLD')),
    CONSTRAINT ck_showtime_seats_booking CHECK ((status = 'AVAILABLE') = (booking_id IS NULL))
)
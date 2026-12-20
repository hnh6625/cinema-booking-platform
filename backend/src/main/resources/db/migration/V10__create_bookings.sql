CREATE TABLE bookings (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY ,
    user_id BIGINT NOT NULL REFERENCES users(id),
    showtime_id BIGINT NOT NULL REFERENCES showtimes(id),
    status VARCHAR(20) NOT NULL,
    total_amount BIGINT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    booking_code VARCHAR(20),
    created_at TIMESTAMPTZ NOT NULL,
    confirmed_at TIMESTAMPTZ,
    CONSTRAINT ck_bookings_status CHECK (status IN ('PENDING', 'CONFIRMED', 'EXPIRED', 'RELEASED', 'PAYMENT_FAILED')),
    CONSTRAINT ck_bookings_total_amount CHECK (total_amount >= 0),
    CONSTRAINT ck_bookings_confirmed CHECK (status <> 'CONFIRMED' OR (booking_code IS NOT NULL AND confirmed_at IS NOT NULL)),
    CONSTRAINT uq_bookings_booking_code UNIQUE (booking_code)
);

CREATE UNIQUE INDEX ux_bookings_user_pending ON bookings (user_id) WHERE status = 'PENDING';

CREATE INDEX ix_bookings_showtime_id ON bookings (showtime_id);

CREATE INDEX ix_bookings_pending_expires_at ON bookings (expires_at) WHERE status = 'PENDING';

CREATE TABLE booking_seats (
                               booking_id BIGINT NOT NULL REFERENCES bookings(id),
                               showtime_seat_id BIGINT NOT NULL REFERENCES showtime_seats(id),
                               price BIGINT NOT NULL,
                               PRIMARY KEY (booking_id, showtime_seat_id),
                               CONSTRAINT ck_booking_seats_price CHECK (price >= 0)
);

CREATE INDEX ix_booking_seats_showtime_seat_id ON booking_seats (showtime_seat_id);

ALTER TABLE showtime_seats
    ADD CONSTRAINT fk_showtime_seats_booking FOREIGN KEY (booking_id) REFERENCES bookings(id);

CREATE INDEX ix_showtime_seats_booking_id ON showtime_seats (booking_id);
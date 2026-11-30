CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE showtimes
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    movie_id   BIGINT     NOT NULL REFERENCES movies (id),
    room_id    BIGINT     NOT NULL REFERENCES rooms (id),
    start_time TIMESTAMPTZ NOT NULL,
    end_time   TIMESTAMPTZ NOT NULL,
    blocked_until TIMESTAMPTZ NOT NULL,
    base_price BIGINT NOT NULL,
    vip_surcharge BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_showtimes_end_after_start CHECK (end_time > start_time),
    CONSTRAINT ck_showtimes_blocked_after_end CHECK (blocked_until > end_time),
    CONSTRAINT ck_showtimes_base_price_non_negative CHECK (base_price >= 0),
    CONSTRAINT ck_showtimes_vip_surcharge_non_negative CHECK (vip_surcharge >= 0),
    CONSTRAINT ex_showtimes_no_overlap EXCLUDE USING gist (
        room_id WITH =,
        tstzrange(start_time, blocked_until) WITH &&
    )
);
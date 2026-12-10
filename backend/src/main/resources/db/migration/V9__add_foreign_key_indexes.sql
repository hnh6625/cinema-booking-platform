CREATE INDEX ix_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX ix_movie_genres_genre_id ON movie_genres (genre_id);
CREATE INDEX ix_showtimes_movie_start ON showtimes (movie_id, start_time);
package com.hnh6625.cinema.showtime.exception;

import com.hnh6625.cinema.common.exception.InvalidRequestException;

public class ShowtimeInPastException extends InvalidRequestException {
    public ShowtimeInPastException() {
        super("A showtime cannot start in the past.");
    }
}

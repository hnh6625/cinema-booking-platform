package com.hnh6625.cinema.auth.exception;

import com.hnh6625.cinema.common.web.UnauthorizedException;

public class InvalidRefreshTokenException extends UnauthorizedException {
    public InvalidRefreshTokenException() {
        super("Invalid refresh token");
    }
}
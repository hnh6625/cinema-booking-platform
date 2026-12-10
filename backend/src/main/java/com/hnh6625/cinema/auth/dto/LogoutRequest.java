package com.hnh6625.cinema.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LogoutRequest(
        @NotBlank
        @Size(max = 255)
        String refreshToken
) {
    @Override
    public String toString() {
        return "LogoutRequest[refreshToken=[PROTECTED]]";
    }
}
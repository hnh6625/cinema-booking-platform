package com.hnh6625.cinema.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshRequest(
        @NotBlank
        @Size(max = 255)
        String refreshToken
) {
    @Override
    public String toString() {
        return "RefreshRequest[refreshToken=[PROTECTED]]";
    }
}

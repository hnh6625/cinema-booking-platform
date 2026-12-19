package com.hnh6625.cinema.auth.config;

import com.hnh6625.cinema.auth.entity.Role;
import com.hnh6625.cinema.auth.entity.User;
import com.hnh6625.cinema.auth.repository.RefreshTokenRepository;
import com.hnh6625.cinema.auth.service.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

public class JwtConfigTest {
    private static final Instant ISSUED_AT = Instant.parse("2030-01-01T00:00:00Z");
    private static final Instant EXPIRES_AT = ISSUED_AT.plus(Duration.ofMinutes(15));

    private final JwtConfig config = new JwtConfig();
    private JwtProperties properties;
    private User user;

    @BeforeEach
    void setUp() {
        properties = new JwtProperties("a".repeat(32), Duration.ofMinutes(15), Duration.ofDays(7));
        user = new User("a@x.com", "+84901234567", "hash", Role.USER, ISSUED_AT);
        ReflectionTestUtils.setField(user, "id", 42L);
    }

    private String tokenIssuedAt(Instant issuedAt) {
        TokenService tokenService = new TokenService(
                config.jwtEncoder(properties),
                properties,
                Clock.fixed(issuedAt, ZoneOffset.UTC),
                mock(RefreshTokenRepository.class));
        return tokenService.createAccessToken(user);
    }

    private JwtDecoder decoderAt(Instant now) {
        return config.jwtDecoder(properties, Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void jwtDecoder_acceptsATokenOneSecondBeforeExpiry() {
        String token = tokenIssuedAt(ISSUED_AT);

        Jwt jwt = decoderAt(EXPIRES_AT.minusSeconds(1)).decode(token);

        assertThat(jwt.getSubject()).isEqualTo("42");
    }

    @Test
    void jwtDecoder_acceptsATokenExactlyAtExpiry() {
        String token = tokenIssuedAt(ISSUED_AT);

        Jwt jwt = decoderAt(EXPIRES_AT).decode(token);

        assertThat(jwt.getSubject()).isEqualTo("42");
    }

    @Test
    void jwtDecoder_rejectsATokenOneSecondAfterExpiry() {
        String token = tokenIssuedAt(ISSUED_AT);

        assertThatThrownBy(() -> decoderAt(EXPIRES_AT.plusSeconds(1)).decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void jwtDecoder_readsTimeFromItsClockNotFromTheSystemClock() {
        Instant longAgo = Instant.parse("2020-01-01T00:00:00Z");
        String token = tokenIssuedAt(longAgo);

        Jwt jwt = decoderAt(longAgo.plusSeconds(60)).decode(token);

        assertThat(jwt.getSubject()).isEqualTo("42");
    }
}
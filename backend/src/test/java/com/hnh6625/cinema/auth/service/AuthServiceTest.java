package com.hnh6625.cinema.auth.service;

import com.hnh6625.cinema.auth.TokenHasher;
import com.hnh6625.cinema.auth.dto.*;
import com.hnh6625.cinema.auth.entity.RefreshToken;
import com.hnh6625.cinema.auth.entity.Role;
import com.hnh6625.cinema.auth.entity.User;
import com.hnh6625.cinema.auth.exception.*;
import com.hnh6625.cinema.auth.repository.RefreshTokenRepository;
import com.hnh6625.cinema.auth.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.assertj.core.api.ThrowableAssert.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private final Clock clock = Clock.fixed(Instant.parse("2026-10-22T05:00:00Z"), ZoneOffset.UTC);

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository,passwordEncoder,clock, tokenService, refreshTokenRepository);
    }

    private User existingUser() {
        return new User("a@x.com", "+84901234567", "hashed", Role.USER, Instant.now());
    }

    private LoginResponse tokens() {
        return new LoginResponse("access", "refresh", "Bearer", 900L);
    }

    private User userWithId(Long id) {
        User user = existingUser();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private RefreshToken tokenOf(User user, Instant usedAt) {
        RefreshToken token = new RefreshToken(user, "hash", clock.instant().plusSeconds(3600), clock.instant());
        ReflectionTestUtils.setField(token, "usedAt", usedAt);
        return token;
    }

    @Test
    void register_withValidRequest_savesUserAndReturnsResponse() {
        RegisterRequest request = validRequest();
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RegisterResponse response = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertThat(savedUser.getEmail()).isEqualTo("a@x.com");
        assertThat(savedUser.getPhone()).isEqualTo("+84901234567");
        assertThat(savedUser.getPasswordHash()).isEqualTo("hashed");
        assertThat(savedUser.getPasswordHash())
                .isNotEqualTo("password123");
        assertThat(savedUser.getRole()).isEqualTo(Role.USER);
        assertThat(savedUser.getCreatedAt())
                .isEqualTo(Instant.parse("2026-10-22T05:00:00Z"));
        assertThat(response.role()).isEqualTo(Role.USER);
        assertThat(response.phone()).isEqualTo("+84901234567");
    }

    @Test
    void register_whenEmailAlreadyUsed_throwsEmailAlreadyUsedException() {

        when(userRepository.existsByEmailIgnoreCase("a@x.com")).thenReturn(Boolean.TRUE);

        assertThatThrownBy(() -> authService.register(validRequest()))
                .isInstanceOf(EmailAlreadyUsedException.class);

        verify(userRepository, never()).saveAndFlush(any(User.class));
        verifyNoInteractions(passwordEncoder);

    }

    @Test
    void register_whenPhoneAlreadyUsed_throwPhoneAlreadyUsedException() {
        when(userRepository.existsByPhone("+84901234567")).thenReturn(Boolean.TRUE);

        assertThatThrownBy(() -> authService.register(validRequest()))
                .isInstanceOf(PhoneAlreadyUsedException.class);
        verify(userRepository, never()).saveAndFlush(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void register_whenPhoneInvalid_throwsInvalidPhoneNumberException() {
        RegisterRequest request = new RegisterRequest(
                "a@x.com",
                "abc",
                "password123"
        );

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(InvalidPhoneNumberException.class);

        verifyNoInteractions(passwordEncoder, userRepository);
    }

    @Test
    void register_whenEmailIndexViolated_throwsEmailAlreadyUsedException() {
        ConstraintViolationException cve = new ConstraintViolationException(
                "duplicate",
                new SQLException(),
                "ux_users_email_lower"
        );

        DataIntegrityViolationException ex = new DataIntegrityViolationException("duplicate",cve);
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(ex);

        assertThatThrownBy(() -> authService.register(validRequest()))
                .isInstanceOf(EmailAlreadyUsedException.class);
    }

    @Test
    void register_whenPhoneIndexViolated_throwsPhoneAlreadyUsedException() {
        ConstraintViolationException cve = new ConstraintViolationException(
                "duplicate",
                new SQLException(),
                "ux_users_phone"
        );
        DataIntegrityViolationException ex = new DataIntegrityViolationException("duplicate", cve);
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(ex);
        assertThatThrownBy(() -> authService.register(validRequest()))
                .isInstanceOf(PhoneAlreadyUsedException.class);

    }

    @Test
    void register_whenOtherIntegrityViolation_rethrowsOriginalError() {
        ConstraintViolationException cve = new ConstraintViolationException(
                "duplicate",
                new SQLException(),
                "some_other_constraint"
        );

        DataIntegrityViolationException ex = new DataIntegrityViolationException("duplicate", cve);
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(ex);
        assertThatThrownBy(() -> authService.register(validRequest()))
                .isSameAs(ex);
    }

    @Test
    void login_withEmailAndCorrectPassword_returnsTokens() {
        User user = existingUser();
        LoginResponse expected = tokens();
        when(userRepository.findByEmailIgnoreCase("a@x.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
        when(tokenService.issueTokens(user)).thenReturn(expected);

        LoginResponse response = authService.login(new LoginRequest("a@x.com", "password123"));

        assertThat(response).isSameAs(expected);
    }

    @Test
    void login_withLocalPhone_looksUpByNormalizedPhone() {
        User user = existingUser();
        LoginResponse expected = tokens();
        when(userRepository.findByPhone("+84901234567")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
        when(tokenService.issueTokens(user)).thenReturn(expected);

        LoginResponse response = authService.login(new LoginRequest("0901234567", "password123"));

        assertThat(response).isSameAs(expected);
        verify(userRepository, never()).findByEmailIgnoreCase(any());
    }

    @Test
    void login_whenUserNotFound_throwsInvalidCredentials() {
        when(userRepository.findByEmailIgnoreCase("a@x.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("a@x.com", "password123")))
                .isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(tokenService);
    }

    @Test
    void login_whenPasswordWrong_throwsInvalidCredentials() {
        User user = existingUser();
        when(userRepository.findByEmailIgnoreCase("a@x.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("a@x.com", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(tokenService);
    }

    @Test
    void login_whenPhoneInvalid_throwsInvalidCredentialsNotInvalidPhone() {
        assertThatThrownBy(() -> authService.login(new LoginRequest("abc", "password123")))
                .isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(userRepository, tokenService);
    }

    @Test
    void login_failures_haveSameMessage() {
        User user = existingUser();
        when(userRepository.findByEmailIgnoreCase("a@x.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase("nobody@x.com")).thenReturn(Optional.empty());

        Throwable wrongPassword = catchThrowable(
                () -> authService.login(new LoginRequest("a@x.com", "wrong")));
        Throwable unknownUser = catchThrowable(
                () -> authService.login(new LoginRequest("nobody@x.com", "password123")));

        assertThat(wrongPassword).isInstanceOf(InvalidCredentialsException.class);
        assertThat(unknownUser).isInstanceOf(InvalidCredentialsException.class);
        assertThat(wrongPassword.getMessage()).isEqualTo(unknownUser.getMessage());
    }


    private RegisterRequest validRequest() {
        return new RegisterRequest(
                "a@x.com",
                "0901234567",
                "password123"
        );
    }

    @Test
    void refresh_withValidToken_returnsNewTokensForItsUser() {
        User user = userWithId(7L);
        String hash = TokenHasher.sha256Hex("raw-token");
        when(refreshTokenRepository.markUsed(hash, clock.instant())).thenReturn(1);
        when(refreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(tokenOf(user, clock.instant())));
        when(tokenService.issueTokens(user)).thenReturn(tokens());

        LoginResponse response = authService.refresh(new RefreshRequest("raw-token"));

        assertThat(response).isEqualTo(tokens());
        verify(refreshTokenRepository, never()).revokeAllOfUser(any(), any());
    }

    @Test
    void refresh_withUnknownToken_throwsAndRevokesNothing() {
        String hash = TokenHasher.sha256Hex("raw-token");
        when(refreshTokenRepository.markUsed(hash, clock.instant())).thenReturn(0);
        when(refreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("raw-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(refreshTokenRepository, never()).revokeAllOfUser(any(), any());
        verifyNoInteractions(tokenService);
    }

    @Test
    void refresh_withAlreadyUsedToken_revokesEveryTokenOfItsUserAndThrows() {
        User user = userWithId(7L);
        String hash = TokenHasher.sha256Hex("raw-token");
        when(refreshTokenRepository.markUsed(hash, clock.instant())).thenReturn(0);
        when(refreshTokenRepository.findByTokenHash(hash))
                .thenReturn(Optional.of(tokenOf(user, clock.instant().minusSeconds(60))));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("raw-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(refreshTokenRepository).revokeAllOfUser(7L, clock.instant());
        verifyNoInteractions(tokenService);
    }

    @Test
    void refresh_withUnusedButInvalidToken_throwsWithoutRevokingEverything() {
        User user = userWithId(7L);
        String hash = TokenHasher.sha256Hex("raw-token");
        when(refreshTokenRepository.markUsed(hash, clock.instant())).thenReturn(0);
        when(refreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(tokenOf(user, null)));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("raw-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(refreshTokenRepository, never()).revokeAllOfUser(any(), any());
    }

    @Test
    void logout_revokesTheHashOfThePresentedToken() {
        String hash = TokenHasher.sha256Hex("raw-token");

        authService.logout(new LogoutRequest("raw-token"));

        verify(refreshTokenRepository).revoke(hash, clock.instant());
    }

    @Test
    void logout_whenNothingWasRevoked_doesNotThrow() {
        String hash = TokenHasher.sha256Hex("raw-token");
        when(refreshTokenRepository.revoke(hash, clock.instant())).thenReturn(0);

        assertThatCode(() -> authService.logout(new LogoutRequest("raw-token")))
                .doesNotThrowAnyException();
    }

}

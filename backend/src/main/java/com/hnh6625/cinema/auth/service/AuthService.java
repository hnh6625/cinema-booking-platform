package com.hnh6625.cinema.auth.service;

import com.hnh6625.cinema.auth.PhoneNumberNormalizer;
import com.hnh6625.cinema.auth.TokenHasher;
import com.hnh6625.cinema.auth.dto.*;
import com.hnh6625.cinema.auth.entity.RefreshToken;
import com.hnh6625.cinema.auth.entity.Role;
import com.hnh6625.cinema.auth.entity.User;
import com.hnh6625.cinema.auth.exception.*;
import com.hnh6625.cinema.auth.repository.RefreshTokenRepository;
import com.hnh6625.cinema.auth.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

@Service
public class AuthService {
    private static final String EMAIL_UNIQUE_CONSTRAINT = "ux_users_email_lower";
    private static final String PHONE_UNIQUE_CONSTRAINT = "ux_users_phone";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final TokenService tokenService;
    private final RefreshTokenRepository refreshTokenRepository;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, Clock clock, TokenService tokenService, RefreshTokenRepository refreshTokenRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.tokenService = tokenService;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String normalizePhone = PhoneNumberNormalizer.normalize(request.phone());
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new EmailAlreadyUsedException("Email is already registered.");
        }
        if (userRepository.existsByPhone(normalizePhone)) {
            throw new PhoneAlreadyUsedException("Phone is already registered.");
        }
        String hashPassword = passwordEncoder.encode(request.password());

        User user = new User(
                request.email(),
                normalizePhone,
                hashPassword,
                Role.USER,
                clock.instant());
        try {
            User saved = userRepository.saveAndFlush(user);
            return RegisterResponse.from(saved);
        } catch (DataIntegrityViolationException ex) {
            String constraintName = findConstraintName(ex);
            if (EMAIL_UNIQUE_CONSTRAINT.equals(constraintName)) {
                throw new EmailAlreadyUsedException("Email is already registered.");
            }
            if (PHONE_UNIQUE_CONSTRAINT.equals(constraintName)) {
                throw new PhoneAlreadyUsedException("Phone is already registered.");
            }
            throw ex;
        }
    }
    private String findConstraintName(DataIntegrityViolationException ex) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof ConstraintViolationException cve) {
                return cve.getConstraintName();
            }

            cause = cause.getCause();
        }
        return null;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        User user = findUser(request.identifier())
                .filter(found -> passwordEncoder.matches(request.password(),found.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);

        return tokenService.issueTokens(user);
    }

    private Optional<User> findUser(String identifier) {
        String trimmed = identifier.trim();
        if (trimmed.contains("@")) {
            return userRepository.findByEmailIgnoreCase(trimmed);
        }
        try {
            return userRepository.findByPhone(PhoneNumberNormalizer.normalize(trimmed));
        } catch (InvalidPhoneNumberException e) {
            return Optional.empty();
        }
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public LoginResponse refresh(RefreshRequest request) {
        String tokenHash = TokenHasher.sha256Hex(request.refreshToken());
        Instant now = clock.instant();

        if (refreshTokenRepository.markUsed(tokenHash, now) == 1) {
            RefreshToken token = refreshTokenRepository.findByTokenHash(tokenHash).orElseThrow();
            return tokenService.issueTokens(token.getUser());
        }

        refreshTokenRepository.findByTokenHash(tokenHash)
                .filter(token -> token.getUsedAt() != null)
                .ifPresent(token -> refreshTokenRepository.revokeAllOfUser(token.getUser().getId(), now));

        throw new InvalidRefreshTokenException();
    }

    @Transactional
    public void logout(LogoutRequest request) {
        refreshTokenRepository.revoke(TokenHasher.sha256Hex(request.refreshToken()), clock.instant());
    }
}

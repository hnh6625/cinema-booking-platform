package com.hnh6625.cinema.auth.repository;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.auth.entity.RefreshToken;
import com.hnh6625.cinema.auth.entity.Role;
import com.hnh6625.cinema.auth.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class RefreshTokenRepositoryTest extends AbstractIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final Instant NOW = Instant.parse("2026-12-09T05:00:00Z");

    private User saveUser(String email, String phone) {
        return userRepository.save(new User(email, phone, "hash", Role.USER, NOW.minus(Duration.ofDays(1))));
    }

    private RefreshToken saveToken(User user, String hash, Instant expiresAt) {
        return refreshTokenRepository.save(
                new RefreshToken(user, hash, expiresAt, NOW.minus(Duration.ofHours(1))));
    }

    private RefreshToken reload(Long id) {
        entityManager.flush();
        entityManager.clear();
        return refreshTokenRepository.findById(id).orElseThrow();
    }

    @Test
    void save_andFindById_returnsToken() {
        User user = userRepository.save(
                new User("a@x.com", "+84901234567", "hash", Role.USER, Instant.now()));
        Instant createdAt = Instant.parse("2026-10-28T05:00:00Z");
        Instant expiresAt = createdAt.plus(Duration.ofDays(7));
        RefreshToken token = new RefreshToken(user, "a".repeat(64), expiresAt, createdAt);

        RefreshToken saved = refreshTokenRepository.save(token);
        entityManager.flush();
        entityManager.clear();
        Optional<RefreshToken> found = refreshTokenRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getTokenHash()).isEqualTo("a".repeat(64));
        assertThat(found.get().getExpiresAt()).isEqualTo(expiresAt);
        assertThat(found.get().getCreatedAt()).isEqualTo(createdAt);
        assertThat(found.get().getUsedAt()).isNull();
        assertThat(found.get().getRevokedAt()).isNull();
    }

    @Test
    void save_whenTokenHashDuplicated_throws() {
        User user = userRepository.save(
                new User("a@x.com", "+84901234567", "hash", Role.USER, Instant.now()));
        Instant createdAt = Instant.parse("2026-10-28T05:00:00Z");
        Instant expiresAt = createdAt.plus(Duration.ofDays(7));
        String sameHash = "b".repeat(64);
        RefreshToken tokenA = new RefreshToken(user, sameHash, expiresAt, createdAt);
        RefreshToken tokenB = new RefreshToken(user, sameHash, expiresAt, createdAt);

        refreshTokenRepository.saveAndFlush(tokenA);

        assertThatThrownBy(() -> refreshTokenRepository.saveAndFlush(tokenB))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findByTokenHash_returnsTheMatchingToken() {
        User user = saveUser("a@x.com", "+84901234567");
        RefreshToken saved = saveToken(user, "a".repeat(64), NOW.plus(Duration.ofDays(7)));
        entityManager.flush();

        Optional<RefreshToken> found = refreshTokenRepository.findByTokenHash("a".repeat(64));

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(saved.getId());
    }

    @Test
    void findByTokenHash_whenUnknown_returnsEmpty() {
        assertThat(refreshTokenRepository.findByTokenHash("z".repeat(64))).isEmpty();
    }

    @Test
    void markUsed_whenTokenIsFresh_returns1AndSetsUsedAt() {
        User user = saveUser("a@x.com", "+84901234567");
        Long id = saveToken(user, "a".repeat(64), NOW.plus(Duration.ofDays(7))).getId();

        int updated = refreshTokenRepository.markUsed("a".repeat(64), NOW);

        assertThat(updated).isEqualTo(1);
        assertThat(reload(id).getUsedAt()).isEqualTo(NOW);
    }

    @Test
    void markUsed_whenAlreadyUsed_returns0() {
        User user = saveUser("a@x.com", "+84901234567");
        Long id = saveToken(user, "a".repeat(64), NOW.plus(Duration.ofDays(7))).getId();
        jdbcTemplate.update("update refresh_tokens set used_at = ? where id = ?",
                java.sql.Timestamp.from(NOW.minusSeconds(60)), id);

        int updated = refreshTokenRepository.markUsed("a".repeat(64), NOW);

        assertThat(updated).isZero();
    }

    @Test
    void markUsed_whenRevoked_returns0() {
        User user = saveUser("a@x.com", "+84901234567");
        Long id = saveToken(user, "a".repeat(64), NOW.plus(Duration.ofDays(7))).getId();
        jdbcTemplate.update("update refresh_tokens set revoked_at = ? where id = ?",
                java.sql.Timestamp.from(NOW.minusSeconds(60)), id);

        int updated = refreshTokenRepository.markUsed("a".repeat(64), NOW);

        assertThat(updated).isZero();
    }

    @Test
    void markUsed_oneSecondBeforeExpiry_returns1() {
        User user = saveUser("a@x.com", "+84901234567");
        saveToken(user, "a".repeat(64), NOW.plusSeconds(1));

        assertThat(refreshTokenRepository.markUsed("a".repeat(64), NOW)).isEqualTo(1);
    }

    @Test
    void markUsed_exactlyAtExpiry_returns0() {
        User user = saveUser("a@x.com", "+84901234567");
        saveToken(user, "a".repeat(64), NOW);

        assertThat(refreshTokenRepository.markUsed("a".repeat(64), NOW)).isZero();
    }

    @Test
    void markUsed_whenHashUnknown_returns0() {
        assertThat(refreshTokenRepository.markUsed("z".repeat(64), NOW)).isZero();
    }

    @Test
    void revokeAllOfUser_revokesTheActiveTokensOfThatUser() {
        User user = saveUser("a@x.com", "+84901234567");
        Long first = saveToken(user, "a".repeat(64), NOW.plus(Duration.ofDays(7))).getId();
        Long second = saveToken(user, "b".repeat(64), NOW.plus(Duration.ofDays(7))).getId();

        int updated = refreshTokenRepository.revokeAllOfUser(user.getId(), NOW);

        assertThat(updated).isEqualTo(2);
        assertThat(reload(first).getRevokedAt()).isEqualTo(NOW);
        assertThat(reload(second).getRevokedAt()).isEqualTo(NOW);
    }

    @Test
    void revokeAllOfUser_leavesOtherUsersAndEarlierRevocationsUntouched() {
        User user = saveUser("a@x.com", "+84901234567");
        User other = saveUser("b@x.com", "+84907654321");
        Instant earlier = NOW.minusSeconds(3600);
        Long alreadyRevoked = saveToken(user, "a".repeat(64), NOW.plus(Duration.ofDays(7))).getId();
        jdbcTemplate.update("update refresh_tokens set revoked_at = ? where id = ?",
                java.sql.Timestamp.from(earlier), alreadyRevoked);
        Long otherUsersToken = saveToken(other, "b".repeat(64), NOW.plus(Duration.ofDays(7))).getId();

        int updated = refreshTokenRepository.revokeAllOfUser(user.getId(), NOW);

        assertThat(updated).isZero();
        assertThat(reload(alreadyRevoked).getRevokedAt()).isEqualTo(earlier);
        assertThat(reload(otherUsersToken).getRevokedAt()).isNull();
    }

    @Test
    void revoke_whenActive_returns1AndSetsRevokedAt() {
        User user = saveUser("a@x.com", "+84901234567");
        Long id = saveToken(user, "a".repeat(64), NOW.plus(Duration.ofDays(7))).getId();

        int updated = refreshTokenRepository.revoke("a".repeat(64), NOW);

        assertThat(updated).isEqualTo(1);
        assertThat(reload(id).getRevokedAt()).isEqualTo(NOW);
    }

    @Test
    void revoke_whenAlreadyRevoked_returns0AndKeepsTheOriginalTime() {
        User user = saveUser("a@x.com", "+84901234567");
        Long id = saveToken(user, "a".repeat(64), NOW.plus(Duration.ofDays(7))).getId();
        Instant earlier = NOW.minusSeconds(3600);
        jdbcTemplate.update("update refresh_tokens set revoked_at = ? where id = ?",
                java.sql.Timestamp.from(earlier), id);

        int updated = refreshTokenRepository.revoke("a".repeat(64), NOW);

        assertThat(updated).isZero();
        assertThat(reload(id).getRevokedAt()).isEqualTo(earlier);
    }

    @Test
    void revoke_whenTokenIsUnknown_returns0() {
        assertThat(refreshTokenRepository.revoke("z".repeat(64), NOW)).isZero();
    }

    @Test
    void revoke_whenTokenWasAlreadyUsed_stillRevokesIt() {
        User user = saveUser("a@x.com", "+84901234567");
        Long id = saveToken(user, "a".repeat(64), NOW.plus(Duration.ofDays(7))).getId();
        jdbcTemplate.update("update refresh_tokens set used_at = ? where id = ?",
                java.sql.Timestamp.from(NOW.minusSeconds(60)), id);

        assertThat(refreshTokenRepository.revoke("a".repeat(64), NOW)).isEqualTo(1);
    }
}
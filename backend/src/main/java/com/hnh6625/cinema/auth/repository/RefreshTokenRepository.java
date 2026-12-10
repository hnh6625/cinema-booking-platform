package com.hnh6625.cinema.auth.repository;

import com.hnh6625.cinema.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken t
               set t.usedAt = :now
             where t.tokenHash = :tokenHash
               and t.usedAt is null
               and t.revokedAt is null
               and t.expiresAt > :now
            """)
    int markUsed(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken t 
               set t.revokedAt = :now
            where t.user.id = :userId
               and t.revokedAt is null
            """)
    int revokeAllOfUser(@Param("userId") Long userId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken t
                set t.revokedAt = :now
            where t.tokenHash = :tokenHash
                and t.revokedAt is null
            """)
    int revoke(@Param("tokenHash") String tokenHas, @Param("now") Instant now);
}

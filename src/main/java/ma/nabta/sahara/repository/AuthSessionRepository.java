package ma.nabta.sahara.repository;

import ma.nabta.sahara.entity.AuthSession;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AuthSessionRepository extends JpaRepository<AuthSession, Long> {

    Optional<AuthSession> findByTokenHash(String tokenHash);

    @Modifying
    @Query("DELETE FROM AuthSession s WHERE s.tokenHash = :tokenHash")
    int deleteByTokenHash(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("DELETE FROM AuthSession s WHERE s.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM AuthSession s WHERE s.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);

    List<AuthSession> findByUserIdAndExpiresAtAfterOrderByCreatedAtDesc(Long userId, Instant now);

    @Modifying
    @Query("DELETE FROM AuthSession s WHERE s.id = :id AND s.userId = :userId")
    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM AuthSession s WHERE s.userId = :userId AND s.tokenHash <> :tokenHash")
    int deleteOthersByUserId(@Param("userId") Long userId, @Param("tokenHash") String tokenHash);
}

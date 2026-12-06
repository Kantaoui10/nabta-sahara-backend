package ma.nabta.sahara.repository;

import ma.nabta.sahara.entity.Notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop50ByUser_IdOrderByCreatedAtDesc(Long userId);

    Optional<Notification> findByIdAndUser_Id(Long id, Long userId);

    long countByUser_IdAndReadAtIsNull(Long userId);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.user.id = :userId and n.readAt is null")
    int markAllRead(Long userId, Instant now);

    @Modifying
    @Query("delete from Notification n where n.user.id = :userId")
    int deleteAllForUser(Long userId);

    boolean existsByUser_IdAndTitleKeyAndPlotNameAndCreatedAtGreaterThanEqual(
            Long userId, String titleKey, String plotName, Instant since);
}

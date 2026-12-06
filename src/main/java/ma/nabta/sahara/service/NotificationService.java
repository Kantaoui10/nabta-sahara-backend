package ma.nabta.sahara.service;

import ma.nabta.sahara.dto.notification.NotificationResponse;
import ma.nabta.sahara.entity.Notification;
import ma.nabta.sahara.entity.User;
import ma.nabta.sahara.exception.ResourceNotFoundException;
import ma.nabta.sahara.repository.NotificationRepository;
import ma.nabta.sahara.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Every operation is scoped to the authenticated user. */
@Service
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(Long userId) {
        return notificationRepository.findTop50ByUser_IdOrderByCreatedAtDesc(userId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUser_IdAndReadAtIsNull(userId);
    }

    public NotificationResponse markRead(Long id, Long userId) {
        Notification n = notificationRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
        }
        return toResponse(notificationRepository.save(n));
    }

    public int markAllRead(Long userId) {
        return notificationRepository.markAllRead(userId, Instant.now());
    }

    public void delete(Long id, Long userId) {
        Notification n = notificationRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        notificationRepository.delete(n);
    }

    public int clear(Long userId) {
        return notificationRepository.deleteAllForUser(userId);
    }

    /** Creates a notification for a user (used by the recommendation / irrigation services). */
    public void notifyUser(Long userId, String type, String severity, String titleKey, String bodyKey,
                           String plotName, Double amountLiters, Long referenceId) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return;
        }
        Notification n = new Notification();
        n.setUser(user);
        n.setType(type);
        n.setSeverity(severity);
        n.setTitleKey(titleKey);
        n.setBodyKey(bodyKey);
        n.setPlotName(plotName);
        n.setAmountLiters(amountLiters);
        n.setReferenceId(referenceId);
        notificationRepository.save(n);
    }

    /** Like notifyUser, but skips it when the same title/plot was already sent since {@code since}. */
    public void notifyUserOnce(Long userId, String type, String severity, String titleKey, String bodyKey,
                               String plotName, Double amountLiters, Long referenceId, Instant since) {
        if (notificationRepository.existsByUser_IdAndTitleKeyAndPlotNameAndCreatedAtGreaterThanEqual(
                userId, titleKey, plotName, since)) {
            return;
        }
        notifyUser(userId, type, severity, titleKey, bodyKey, plotName, amountLiters, referenceId);
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getSeverity(), n.getTitleKey(),
                n.getBodyKey(), n.getPlotName(), n.getAmountLiters(), n.getReferenceId(),
                n.getCreatedAt(), n.getReadAt() != null);
    }
}

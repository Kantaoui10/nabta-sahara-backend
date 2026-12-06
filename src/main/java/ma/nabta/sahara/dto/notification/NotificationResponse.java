package ma.nabta.sahara.dto.notification;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        String type,
        String severity,
        String titleKey,
        String bodyKey,
        String plotName,
        Double amountLiters,
        Long referenceId,
        Instant createdAt,
        boolean read) {
}

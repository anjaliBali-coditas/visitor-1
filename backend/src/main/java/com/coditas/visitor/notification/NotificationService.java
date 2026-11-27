package com.coditas.visitor.notification;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.coditas.visitor.common.ApiException;
import com.coditas.visitor.interview.Interview;
import com.coditas.visitor.mail.EmailMessage;
import com.coditas.visitor.mail.EmailService;
import com.coditas.visitor.user.AppUser;
import com.coditas.visitor.visit.Visit;

@Service
public class NotificationService {

    public record NotificationResponse(Long id, NotificationType type, String title, String message,
                                       Long interviewId, Long visitId, boolean read, Instant createdAt) {
        static NotificationResponse from(Notification n) {
            return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getMessage(),
                    n.getInterview() == null ? null : n.getInterview().getId(),
                    n.getVisit() == null ? null : n.getVisit().getId(),
                    n.getReadAt() != null, n.getCreatedAt());
        }
    }

    public record NotificationFeed(long unreadCount, List<NotificationResponse> items) {}

    private final NotificationRepository repository;
    private final EmailService emailService;

    public NotificationService(NotificationRepository repository, EmailService emailService) {
        this.repository = repository;
        this.emailService = emailService;
    }

    /** Creates an in-app notification and, if {@code email} is given, also emails the recipient. */
    @Transactional
    public void notify(AppUser recipient, Interview interview, Visit visit, NotificationType type, String title,
                       String message, EmailMessage email) {
        if (email != null) {
            emailService.queue(email);
        }
        repository.save(new Notification(recipient, interview, visit, type, title, message,
                email != null && emailService.isEnabled()));
    }

    @Transactional(readOnly = true)
    public NotificationFeed feed(Long userId, boolean unreadOnly, int limit) {
        PageRequest page = PageRequest.of(0, Math.clamp(limit, 1, 200));
        List<Notification> items = unreadOnly
                ? repository.findByRecipientIdAndReadAtIsNullOrderByCreatedAtDesc(userId, page)
                : repository.findByRecipientIdOrderByCreatedAtDesc(userId, page);
        return new NotificationFeed(repository.countByRecipientIdAndReadAtIsNull(userId),
                items.stream().map(NotificationResponse::from).toList());
    }

    @Transactional
    public void markRead(Long userId, Long notificationId) {
        Notification n = repository.findByIdAndRecipientId(notificationId, userId)
                .orElseThrow(() -> ApiException.notFound("Notification"));
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
        }
    }

    @Transactional
    public void markAllRead(Long userId) {
        repository.markAllRead(userId, Instant.now());
    }
}

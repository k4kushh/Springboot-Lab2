package com.homerepair.hub.service;

import com.homerepair.hub.domain.Notification;
import com.homerepair.hub.domain.NotificationType;
import com.homerepair.hub.domain.User;
import com.homerepair.hub.dto.NotificationResponse;
import com.homerepair.hub.dto.PageResponse;
import com.homerepair.hub.dto.UnreadCountResponse;
import com.homerepair.hub.exception.ResourceNotFoundException;
import com.homerepair.hub.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public Notification notify(
            User recipient,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            Long referenceId
    ) {
        Notification notification = new Notification(recipient, type, title, message, referenceType, referenceId);
        return notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> listForUser(Long userId, boolean unreadOnly, Pageable pageable) {
        Page<Notification> page = unreadOnly
                ? notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(userId, pageable)
                : notificationRepository.findByRecipientIdOrderByCreatedAtDesc(userId, pageable);
        return PageResponse.from(page.map(NotificationResponse::from));
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse countUnread(Long userId) {
        return new UnreadCountResponse(notificationRepository.countByRecipientIdAndReadFalse(userId));
    }

    @Transactional
    public NotificationResponse markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findByIdAndRecipientId(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notification.markRead();
        return NotificationResponse.from(notification);
    }

    @Transactional
    public UnreadCountResponse markAllAsRead(Long userId) {
        notificationRepository.markAllReadByRecipientId(userId);
        return new UnreadCountResponse(0L);
    }
}

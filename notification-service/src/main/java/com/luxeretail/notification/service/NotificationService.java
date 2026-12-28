package com.luxeretail.notification.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.luxeretail.notification.enums.NotificationStatus;
import com.luxeretail.notification.model.Notification;
import com.luxeretail.notification.repository.NotificationRepository;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public List<Notification> getAllNotifications() {
        return notificationRepository.findAll();
    }

    public Notification getNotificationById(Long id) {
        return notificationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
    }

    @Transactional
    public Notification createNotification(Notification notification) {
        if (notification.getStatus() == null) {
            notification.setStatus(NotificationStatus.PENDING);
        }
        notification.setId(null);
        return notificationRepository.save(notification);
    }

    @Transactional
    public Notification updateNotification(Long id, Notification request) {
        Notification notification = getNotificationById(id);

        notification.setRecipient(request.getRecipient());
        notification.setSubject(request.getSubject());
        notification.setMessage(request.getMessage());
        if (request.getStatus() != null) {
            notification.setStatus(request.getStatus());
        }

        return notificationRepository.save(notification);
    }

    @Transactional
    public void deleteNotification(Long id) {
        if (!notificationRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found");
        }
        notificationRepository.deleteById(id);
    }
}

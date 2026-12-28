package com.luxeretail.notification.service;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.luxeretail.notification.enums.NotificationStatus;
import com.luxeretail.notification.model.Notification;
import com.luxeretail.notification.repository.NotificationRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    private NotificationService notificationService;
    private Notification notification;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(notificationRepository);

        notification = new Notification();
        notification.setRecipient("customer@example.com");
        notification.setSubject("Order confirmed");
        notification.setMessage("Your order has been confirmed.");
    }

    @Test
    void createNotificationDefaultsStatusToPending() {
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        Notification result = notificationService.createNotification(notification);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getStatus()).isEqualTo(NotificationStatus.PENDING);
        verify(notificationRepository).save(notification);
    }

    @Test
    void createNotificationKeepsRequestedStatus() {
        notification.setStatus(NotificationStatus.SENT);
        when(notificationRepository.save(any(Notification.class))).thenReturn(notification);

        Notification result = notificationService.createNotification(notification);

        assertThat(result.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void getNotificationByIdThrowsWhenNotificationDoesNotExist() {
        when(notificationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.getNotificationById(99L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void updateNotificationChangesFields() {
        Notification existing = new Notification();
        existing.setId(1L);
        existing.setRecipient("old@example.com");
        existing.setSubject("Old subject");
        existing.setMessage("Old message");
        existing.setStatus(NotificationStatus.PENDING);

        Notification request = new Notification();
        request.setRecipient("new@example.com");
        request.setSubject("New subject");
        request.setMessage("New message");
        request.setStatus(NotificationStatus.SENT);

        when(notificationRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(notificationRepository.save(existing)).thenReturn(existing);

        Notification result = notificationService.updateNotification(1L, request);

        assertThat(result.getRecipient()).isEqualTo("new@example.com");
        assertThat(result.getSubject()).isEqualTo("New subject");
        assertThat(result.getMessage()).isEqualTo("New message");
        assertThat(result.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void updateNotificationKeepsExistingStatusWhenRequestOmitsIt() {
        Notification existing = new Notification();
        existing.setId(1L);
        existing.setStatus(NotificationStatus.SENT);

        Notification request = new Notification();
        request.setRecipient("new@example.com");
        request.setSubject("New subject");
        request.setMessage("New message");
        request.setStatus(null);

        when(notificationRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(notificationRepository.save(existing)).thenReturn(existing);

        Notification result = notificationService.updateNotification(1L, request);

        assertThat(result.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void deleteNotificationThrowsWhenNotificationDoesNotExist() {
        when(notificationRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> notificationService.deleteNotification(99L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));

        verify(notificationRepository, never()).deleteById(any(Long.class));
    }

    @Test
    void getAllNotificationsReturnsRepositoryResult() {
        when(notificationRepository.findAll()).thenReturn(List.of(notification));

        assertThat(notificationService.getAllNotifications()).hasSize(1);
    }
}

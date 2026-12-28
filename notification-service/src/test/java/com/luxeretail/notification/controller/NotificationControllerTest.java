package com.luxeretail.notification.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.luxeretail.notification.enums.NotificationStatus;
import com.luxeretail.notification.service.NotificationService;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    @Mock
    private NotificationService notificationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new NotificationController(notificationService))
                .build();
    }

    @Test
    void createNotification() throws Exception {
        mockMvc.perform(post("/api/notifications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "id": 999,
                        "recipient": "customer@example.com",
                        "subject": "Order confirmed",
                        "message": "Your order has been confirmed.",
                        "status": "PENDING"
                    }
                    """))
                .andExpect(status().isCreated());

        verify(notificationService).createNotification(argThat(notification ->
                notification.getId() == null
                && "customer@example.com".equals(notification.getRecipient())
                && "Order confirmed".equals(notification.getSubject())
                && notification.getStatus() == NotificationStatus.PENDING));
    }

    @Test
    void updateNotification() throws Exception {
        mockMvc.perform(put("/api/notifications/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "recipient": "customer@example.com",
                        "subject": "Shipped",
                        "message": "Your order has shipped.",
                        "status": "SENT"
                    }
                    """))
                .andExpect(status().isOk());

        verify(notificationService).updateNotification(
                eq(1L),
                argThat(notification ->
                        notification.getId() == null
                        && "Shipped".equals(notification.getSubject())
                        && notification.getStatus() == NotificationStatus.SENT));
    }

    @Test
    void rejectNotificationWithInvalidEmail() throws Exception {
        mockMvc.perform(post("/api/notifications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "recipient": "not-an-email",
                        "subject": "Order confirmed",
                        "message": "Your order has been confirmed."
                    }
                    """))
                .andExpect(status().isBadRequest());
    }
}

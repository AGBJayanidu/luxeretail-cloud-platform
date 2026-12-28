package com.luxeretail.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.luxeretail.notification.model.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

}

package com.iotmonitor.notification.repository;

import com.iotmonitor.notification.model.NotificationLog;
import com.iotmonitor.notification.model.NotificationStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence access for delivery audit records. */
public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    List<NotificationLog> findByStatus(NotificationStatus status);
}
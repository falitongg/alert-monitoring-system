package com.iotmonitor.notification.strategy;

import com.iotmonitor.notification.model.Alert;

/**
 * Strategy pattern contract for delivering an alert notification.
 * Implementations are interchangeable channels selected at runtime.
 */
public interface NotificationStrategy {

    /** Channel identifier used for selection and audit logging (e.g. EMAIL, LOG). */
    String channel();

    /** Delivers the alert to the recipient; returns {@code true} on success. */
    boolean notify(Alert alert, String recipient);
}
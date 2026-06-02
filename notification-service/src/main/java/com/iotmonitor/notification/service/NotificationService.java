package com.iotmonitor.notification.service;

import com.iotmonitor.notification.model.Alert;
import com.iotmonitor.notification.model.NotificationLog;
import com.iotmonitor.notification.model.NotificationStatus;
import com.iotmonitor.notification.repository.NotificationLogRepository;
import com.iotmonitor.notification.strategy.NotificationStrategy;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Orchestrates alert delivery: selects a Strategy, delivers, and audits the outcome. */
@Slf4j
@Service
public class NotificationService {

    private final Map<String, NotificationStrategy> strategies;
    private final NotificationLogRepository logRepository;
    private final String activeChannel;
    private final String recipient;

    public NotificationService(List<NotificationStrategy> strategies,
                               NotificationLogRepository logRepository,
                               @Value("${notification.active-strategy}") String activeChannel,
                               @Value("${notification.recipient}") String recipient) {
        this.strategies = strategies.stream()
                .collect(Collectors.toMap(NotificationStrategy::channel, Function.identity()));
        this.logRepository = logRepository;
        this.activeChannel = activeChannel;
        this.recipient = recipient;
    }

    /** Delivers one alert through the configured channel and stores a NotificationLog. */
    public void process(Alert alert) {
        NotificationStrategy strategy = strategies.get(activeChannel);
        if (strategy == null) {
            log.error("Unknown notification channel '{}'", activeChannel);
            return;
        }
        boolean delivered = strategy.notify(alert, recipient);
        logRepository.save(new NotificationLog(
                alert.alertId(), recipient, strategy.channel(),
                delivered ? NotificationStatus.SENT : NotificationStatus.FAILED,
                Instant.now()));
    }
}
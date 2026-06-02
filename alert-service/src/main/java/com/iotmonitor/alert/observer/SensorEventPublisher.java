package com.iotmonitor.alert.observer;

import com.iotmonitor.alert.model.Alert;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Subject of the Observer pattern. Fans a created alert out to every registered
 * {@link AlertObserver}. Observer registration is performed by Spring, which
 * injects all AlertObserver beans (ordered by {@code @Order}) into the list.
 */
@Slf4j
@Component
public class SensorEventPublisher {

    private final List<AlertObserver> observers;

    /** Spring supplies every AlertObserver bean, acting as observer registration. */
    public SensorEventPublisher(List<AlertObserver> observers) {
        this.observers = observers;
    }

    /** Notifies all observers; one failing observer never blocks the others. */
    public void notifyAlertCreated(Alert alert) {
        for (AlertObserver observer : observers) {
            try {
                observer.onAlertCreated(alert);
            } catch (RuntimeException ex) {
                log.warn("Observer {} failed for alert {}",
                        observer.getClass().getSimpleName(), alert.getId(), ex);
            }
        }
    }
}
package com.iotmonitor.alert.observer;

import com.iotmonitor.alert.model.Alert;

/**
 * Observer in the Observer pattern. Implementations react to a newly persisted alert.
 * Implementations should be side effect isolated: a failure must not break siblings.
 */
public interface AlertObserver {

    /** Invoked once per created alert, after it has been saved. */
    void onAlertCreated(Alert alert);
}
package com.iotmonitor.alert.event;

/** Type of limit snapshot change received from Sensor Service. */
public enum LimitChangeOperation {
    /** Create or replace the cached limit snapshot for the sensor. */
    UPSERT,
    /** Remove the cached limit snapshot, for example when a sensor is deleted or disabled. */
    DELETE
}

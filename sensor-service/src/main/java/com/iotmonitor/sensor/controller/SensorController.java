package com.iotmonitor.sensor.controller;

import com.iotmonitor.sensor.dto.SensorReadingDto;
import com.iotmonitor.sensor.dto.SensorReadingResponse;
import com.iotmonitor.sensor.dto.SensorRequest;
import com.iotmonitor.sensor.dto.SensorResponse;
import com.iotmonitor.sensor.dto.SensorUpdateRequest;
import com.iotmonitor.sensor.service.SensorService;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sensors")
@RequiredArgsConstructor
public class SensorController {

    private final SensorService sensorService;

    @GetMapping
    public List<SensorResponse> list() {
        return sensorService.listSensors();
    }

    @PostMapping
    public ResponseEntity<SensorResponse> create(@Valid @RequestBody SensorRequest request) {
        SensorResponse created = sensorService.createSensor(request);
        return ResponseEntity.created(URI.create("/api/sensors/" + created.externalId())).body(created);
    }

    @GetMapping("/{sensorId}")
    public SensorResponse get(@PathVariable String sensorId) {
        return sensorService.getSensor(sensorId);
    }

    @PutMapping("/{sensorId}")
    public SensorResponse update(@PathVariable String sensorId, @RequestBody SensorUpdateRequest request) {
        return sensorService.updateSensor(sensorId, request);
    }

    @PatchMapping("/{sensorId}/area/{areaId}")
    public SensorResponse setArea(@PathVariable String sensorId, @PathVariable Long areaId) {
        return sensorService.setSensorArea(sensorId, areaId);
    }

    @PatchMapping("/{sensorId}/alert-limit/{alertLimitId}")
    public SensorResponse setAlertLimit(@PathVariable String sensorId, @PathVariable Long alertLimitId) {
        return sensorService.setSensorAlertLimit(sensorId, alertLimitId);
    }

    @PatchMapping("/{sensorId}/active")
    public SensorResponse setActive(@PathVariable String sensorId, @RequestParam boolean active) {
        return sensorService.setSensorActive(sensorId, active);
    }

    @DeleteMapping("/{sensorId}")
    public ResponseEntity<Void> delete(@PathVariable String sensorId) {
        sensorService.deleteSensor(sensorId);
        return ResponseEntity.noContent().build();
    }

    // TODO: replace this synchronous REST entrypoint with Kafka consumer for sensor-data.
    @PostMapping("/readings")
    public ResponseEntity<SensorReadingResponse> processReading(@Valid @RequestBody SensorReadingDto dto) {
        SensorReadingResponse created = sensorService.processReading(dto);
        return ResponseEntity.created(URI.create("/api/sensors/" + created.sensorId() + "/current")).body(created);
    }

    @GetMapping("/{sensorId}/current")
    public SensorReadingResponse current(@PathVariable String sensorId) {
        return sensorService.getCurrentReading(sensorId);
    }

    @GetMapping("/{sensorId}/history")
    public List<SensorReadingResponse> history(
            @PathVariable String sensorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return sensorService.getHistory(sensorId, from, to);
    }
}

package com.iotmonitor.sensor.controller;

import com.iotmonitor.sensor.dto.AlertLimitRequest;
import com.iotmonitor.sensor.dto.AlertLimitResponse;
import com.iotmonitor.sensor.dto.AlertLimitUpdateRequest;
import com.iotmonitor.sensor.service.AlertLimitService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/limits")
@RequiredArgsConstructor
public class AlertLimitController {

    private final AlertLimitService alertLimitService;

    @GetMapping
    public List<AlertLimitResponse> list() {
        return alertLimitService.listAlertLimits();
    }

    @PostMapping
    public ResponseEntity<AlertLimitResponse> create(@Valid @RequestBody AlertLimitRequest request) {
        AlertLimitResponse created = alertLimitService.createAlertLimit(request);
        return ResponseEntity.created(URI.create("/api/limits/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    public AlertLimitResponse get(@PathVariable Long id) {
        return alertLimitService.getAlertLimit(id);
    }

    @PutMapping("/{id}")
    public AlertLimitResponse update(@PathVariable Long id, @RequestBody AlertLimitUpdateRequest request) {
        return alertLimitService.updateAlertLimit(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        alertLimitService.deleteAlertLimit(id);
        return ResponseEntity.noContent().build();
    }
}

package com.iotmonitor.alert.controller;

import com.iotmonitor.alert.dto.AlertResponse;
import com.iotmonitor.alert.service.AlertService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final AlertService alertService;

    @GetMapping
    public List<AlertResponse> list() {
        return alertService.listAlerts();
    }

    @GetMapping("/active")
    public List<AlertResponse> active() {
        return alertService.listActiveAlerts();
    }

    @PatchMapping("/{id}/resolve")
    public AlertResponse resolve(@PathVariable Long id) {
        return alertService.resolveAlert(id);
    }
}

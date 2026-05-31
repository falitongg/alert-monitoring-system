package com.iotmonitor.sensor.controller;

import com.iotmonitor.sensor.dto.AreaRequest;
import com.iotmonitor.sensor.dto.AreaResponse;
import com.iotmonitor.sensor.dto.AreaUpdateRequest;
import com.iotmonitor.sensor.service.SensorService;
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
@RequestMapping("/api/areas")
@RequiredArgsConstructor
public class AreaController {

    private final SensorService sensorService;

    @GetMapping
    public List<AreaResponse> list() {
        return sensorService.listAreas();
    }

    @PostMapping
    public ResponseEntity<AreaResponse> create(@Valid @RequestBody AreaRequest request) {
        AreaResponse created = sensorService.createArea(request);
        return ResponseEntity.created(URI.create("/api/areas/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    public AreaResponse get(@PathVariable Long id) {
        return sensorService.getArea(id);
    }

    @PutMapping("/{id}")
    public AreaResponse update(@PathVariable Long id, @RequestBody AreaUpdateRequest request) {
        return sensorService.updateArea(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sensorService.deleteArea(id);
        return ResponseEntity.noContent().build();
    }
}

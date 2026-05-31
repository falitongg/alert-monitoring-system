package com.iotmonitor.sensor.service;

import com.iotmonitor.sensor.dto.AreaRequest;
import com.iotmonitor.sensor.dto.AreaResponse;
import com.iotmonitor.sensor.dto.AreaUpdateRequest;
import com.iotmonitor.sensor.exception.ConflictException;
import com.iotmonitor.sensor.exception.NotFoundException;
import com.iotmonitor.sensor.model.Area;
import com.iotmonitor.sensor.repository.AreaRepository;
import com.iotmonitor.sensor.repository.SensorRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AreaService {

    private final AreaRepository areaRepository;
    private final SensorRepository sensorRepository;
    private final SensorMapper mapper;

    @Transactional
    public AreaResponse createArea(AreaRequest request) {
        areaRepository.findByName(request.name()).ifPresent(area -> {
            throw new ConflictException("Area already exists: " + request.name());
        });
        return mapper.toAreaResponse(areaRepository.save(new Area(request.name(), request.description())));
    }

    @Transactional(readOnly = true)
    public List<AreaResponse> listAreas() {
        return areaRepository.findAll().stream().map(mapper::toAreaResponse).toList();
    }

    @Transactional(readOnly = true)
    public AreaResponse getArea(Long id) {
        return mapper.toAreaResponse(findArea(id));
    }

    @Transactional
    public AreaResponse updateArea(Long id, AreaUpdateRequest request) {
        Area area = findArea(id);
        if (request.name() != null && !request.name().isBlank()) {
            areaRepository.findByName(request.name()).ifPresent(existing -> {
                if (!existing.getId().equals(id)) {
                    throw new ConflictException("Area already exists: " + request.name());
                }
            });
            area.setName(request.name());
        }
        if (request.description() != null) {
            area.setDescription(request.description());
        }
        return mapper.toAreaResponse(area);
    }

    @Transactional
    public void deleteArea(Long id) {
        if (sensorRepository.existsByAreaId(id)) {
            throw new ConflictException("Area is used by sensors: " + id);
        }
        areaRepository.delete(findArea(id));
    }

    private Area findArea(Long id) {
        return areaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Area not found: " + id));
    }
}

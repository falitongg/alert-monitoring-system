package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.model.Sensor;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SensorRepository extends JpaRepository<Sensor, Long> {

    Optional<Sensor> findByExternalId(String externalId);

    boolean existsByExternalId(String externalId);

    boolean existsByAreaId(Long areaId);

    boolean existsByAlertLimitId(Long alertLimitId);

    List<Sensor> findByAlertLimitId(Long alertLimitId);

    @Query("""
        select sensor
        from Sensor sensor
        left join sensor.area area
        where (:name is null or lower(sensor.name) like lower(concat('%', :name, '%')))
          and (:area is null or lower(area.name) like lower(concat('%', :area, '%')))
        """)
    List<Sensor> search(
            @Param("name") String name,
            @Param("area") String area);
}

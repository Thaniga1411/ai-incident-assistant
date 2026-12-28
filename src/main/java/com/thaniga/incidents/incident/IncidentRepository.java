package com.thaniga.incidents.incident;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
    List<Incident> findByReporterIdOrderByIdDesc(Long reporterId);
    List<Incident> findByStatusOrderByIdDesc(Status status);
    List<Incident> findAllByOrderByIdDesc();
    List<Incident> findTop500ByStatusOrderByIdDesc(Status status);
}

package com.mesatech.solicitudes.repository;

import com.mesatech.solicitudes.model.SeguimientoCreacion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeguimientoCreacionRepository extends JpaRepository<SeguimientoCreacion, Long> {
    boolean existsByEventId(String eventId);
}

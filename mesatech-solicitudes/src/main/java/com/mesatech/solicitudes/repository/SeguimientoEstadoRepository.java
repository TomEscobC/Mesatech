package com.mesatech.solicitudes.repository;

import com.mesatech.solicitudes.model.SeguimientoEstado;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeguimientoEstadoRepository extends JpaRepository<SeguimientoEstado, Long> {
    boolean existsByEventId(String eventId);
}

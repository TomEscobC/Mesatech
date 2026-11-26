package com.mesatech.catalogo.repository;

import com.mesatech.catalogo.model.RevisionPrioridad;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevisionPrioridadRepository extends JpaRepository<RevisionPrioridad, Long> {
    boolean existsByEventId(String eventId);
}

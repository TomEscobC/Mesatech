package com.mesatech.catalogo.service;

import com.mesatech.catalogo.kafka.dto.PrioridadNombreEvent;
import com.mesatech.catalogo.model.ResultadoRevision;
import com.mesatech.catalogo.model.RevisionPrioridad;
import com.mesatech.catalogo.repository.RevisionPrioridadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

/** Regla del cambio de nombre de prioridad. Persiste en el RDS propio (Catalogo). */
@Service
public class RevisionPrioridadService {

    public record Aplicado(boolean duplicado, ResultadoRevision resultado) { }

    private final RevisionPrioridadRepository repository;

    public RevisionPrioridadService(RevisionPrioridadRepository repository) {
        this.repository = repository;
    }

    /**
     * Si los nombres solo difieren en mayusculas o espacios (extremos o repetidos) es una correccion de formato;
     * cualquier otra diferencia (incluidas las tildes) requiere revision del catalogo.
     */
    public static ResultadoRevision clasificar(String anterior, String nuevo) {
        return normalizar(anterior).equals(normalizar(nuevo))
                ? ResultadoRevision.CORRECCION_FORMATO : ResultadoRevision.REQUIERE_REVISION;
    }

    static String normalizar(String texto) {
        return texto == null ? "" : texto.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    @Transactional
    public Aplicado registrar(PrioridadNombreEvent e, int particion, long offset) {
        ResultadoRevision resultado = clasificar(e.nombreAnterior(), e.nombreNuevo());
        if (repository.existsByEventId(e.eventId())) {
            return new Aplicado(true, resultado);
        }
        repository.save(new RevisionPrioridad(e.eventId(), e.prioridadId(), e.codigo(), e.nombreAnterior(),
                e.nombreNuevo(), resultado, Instant.parse(e.fechaOperacion()), particion, offset));
        return new Aplicado(false, resultado);
    }
}

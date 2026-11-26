package com.mesatech.solicitudes.service;

import com.mesatech.solicitudes.kafka.dto.SolicitudCreadaEvent;
import com.mesatech.solicitudes.kafka.dto.SolicitudEstadoEvent;
import com.mesatech.solicitudes.model.DecisionAtencion;
import com.mesatech.solicitudes.model.SeguimientoCreacion;
import com.mesatech.solicitudes.model.SeguimientoEstado;
import com.mesatech.solicitudes.repository.SeguimientoCreacionRepository;
import com.mesatech.solicitudes.repository.SeguimientoEstadoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Reglas de seguimiento de los consumidores Kafka. Persiste en el RDS propio (Solicitudes). */
@Service
public class SeguimientoService {

    public enum Resultado { PROCESADO, DUPLICADO }

    public record Aplicado(Resultado resultado, DecisionAtencion decision) { }

    private final SeguimientoCreacionRepository creacionRepository;
    private final SeguimientoEstadoRepository estadoRepository;
    private final Set<String> prioridadesPreferentes;

    public SeguimientoService(SeguimientoCreacionRepository creacionRepository,
                              SeguimientoEstadoRepository estadoRepository,
                              @Value("${app.seguimiento.prioridades-preferentes:ALTA,CRITICA}") String preferentes) {
        this.creacionRepository = creacionRepository;
        this.estadoRepository = estadoRepository;
        this.prioridadesPreferentes = Arrays.stream(preferentes.split(","))
                .map(SeguimientoService::normalizar).collect(Collectors.toSet());
    }

    /** Regla 1: prioridad alta (o critica) = atencion preferente; el resto = atencion normal. */
    public DecisionAtencion clasificarCreacion(String prioridad) {
        return prioridadesPreferentes.contains(normalizar(prioridad))
                ? DecisionAtencion.ATENCION_PREFERENTE : DecisionAtencion.ATENCION_NORMAL;
    }

    /** Regla 2: pasar a RESUELTA o CERRADA = sale de atencion; cualquier otro cambio valido continua en seguimiento. */
    public static DecisionAtencion clasificarEstado(String estadoNuevo) {
        return "RESUELTA".equals(estadoNuevo) || "CERRADA".equals(estadoNuevo)
                ? DecisionAtencion.SALE_DE_ATENCION : DecisionAtencion.CONTINUA_EN_SEGUIMIENTO;
    }

    @Transactional
    public Aplicado registrarCreacion(SolicitudCreadaEvent e, int particion, long offset) {
        DecisionAtencion decision = clasificarCreacion(e.prioridad());
        if (creacionRepository.existsByEventId(e.eventId())) {
            return new Aplicado(Resultado.DUPLICADO, decision);
        }
        creacionRepository.save(new SeguimientoCreacion(e.eventId(), e.solicitudId(), e.prioridad(), decision,
                Instant.parse(e.fechaOperacion()), particion, offset));
        return new Aplicado(Resultado.PROCESADO, decision);
    }

    @Transactional
    public Aplicado registrarEstado(SolicitudEstadoEvent e, int particion, long offset) {
        DecisionAtencion decision = clasificarEstado(e.estadoNuevo());
        if (estadoRepository.existsByEventId(e.eventId())) {
            return new Aplicado(Resultado.DUPLICADO, decision);
        }
        estadoRepository.save(new SeguimientoEstado(e.eventId(), e.solicitudId(), e.estadoAnterior(), e.estadoNuevo(),
                decision, Instant.parse(e.fechaOperacion()), particion, offset));
        return new Aplicado(Resultado.PROCESADO, decision);
    }

    /** Ignora mayusculas, tildes y espacios de los extremos al comparar prioridades. */
    static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String sinTildes = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toUpperCase(Locale.ROOT);
    }
}

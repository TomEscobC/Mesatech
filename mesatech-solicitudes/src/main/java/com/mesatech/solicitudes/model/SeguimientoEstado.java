package com.mesatech.solicitudes.model;

import jakarta.persistence.*;
import java.time.Instant;

/** Resultado del flujo solicitudes.estados: sale de atencion o continua en seguimiento. event_id es unico. */
@Entity
@Table(name = "seguimiento_estado", uniqueConstraints = @UniqueConstraint(name = "uk_seg_estado_event", columnNames = "event_id"))
public class SeguimientoEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36)
    private String eventId;

    @Column(name = "solicitud_id", nullable = false)
    private Long solicitudId;

    @Column(name = "estado_anterior", nullable = false, length = 30)
    private String estadoAnterior;

    @Column(name = "estado_nuevo", nullable = false, length = 30)
    private String estadoNuevo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DecisionAtencion decision;

    @Column(name = "fecha_operacion", nullable = false)
    private Instant fechaOperacion;

    @Column(name = "kafka_particion", nullable = false)
    private int kafkaParticion;

    @Column(name = "kafka_offset", nullable = false)
    private long kafkaOffset;

    @Column(name = "fecha_proceso", nullable = false)
    private Instant fechaProceso = Instant.now();

    public SeguimientoEstado() {
    }

    public SeguimientoEstado(String eventId, Long solicitudId, String estadoAnterior, String estadoNuevo,
                             DecisionAtencion decision, Instant fechaOperacion, int kafkaParticion, long kafkaOffset) {
        this.eventId = eventId;
        this.solicitudId = solicitudId;
        this.estadoAnterior = estadoAnterior;
        this.estadoNuevo = estadoNuevo;
        this.decision = decision;
        this.fechaOperacion = fechaOperacion;
        this.kafkaParticion = kafkaParticion;
        this.kafkaOffset = kafkaOffset;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public Long getSolicitudId() { return solicitudId; }
    public String getEstadoAnterior() { return estadoAnterior; }
    public String getEstadoNuevo() { return estadoNuevo; }
    public DecisionAtencion getDecision() { return decision; }
    public Instant getFechaOperacion() { return fechaOperacion; }
    public int getKafkaParticion() { return kafkaParticion; }
    public long getKafkaOffset() { return kafkaOffset; }
    public Instant getFechaProceso() { return fechaProceso; }
}

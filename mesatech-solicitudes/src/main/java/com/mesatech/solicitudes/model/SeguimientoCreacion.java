package com.mesatech.solicitudes.model;

import jakarta.persistence.*;
import java.time.Instant;

/** Resultado del flujo solicitudes.creadas: atencion preferente o normal. event_id es unico (idempotencia). */
@Entity
@Table(name = "seguimiento_creacion", uniqueConstraints = @UniqueConstraint(name = "uk_seg_creacion_event", columnNames = "event_id"))
public class SeguimientoCreacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36)
    private String eventId;

    @Column(name = "solicitud_id", nullable = false)
    private Long solicitudId;

    @Column(nullable = false, length = 20)
    private String prioridad;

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

    public SeguimientoCreacion() {
    }

    public SeguimientoCreacion(String eventId, Long solicitudId, String prioridad, DecisionAtencion decision,
                               Instant fechaOperacion, int kafkaParticion, long kafkaOffset) {
        this.eventId = eventId;
        this.solicitudId = solicitudId;
        this.prioridad = prioridad;
        this.decision = decision;
        this.fechaOperacion = fechaOperacion;
        this.kafkaParticion = kafkaParticion;
        this.kafkaOffset = kafkaOffset;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public Long getSolicitudId() { return solicitudId; }
    public String getPrioridad() { return prioridad; }
    public DecisionAtencion getDecision() { return decision; }
    public Instant getFechaOperacion() { return fechaOperacion; }
    public int getKafkaParticion() { return kafkaParticion; }
    public long getKafkaOffset() { return kafkaOffset; }
    public Instant getFechaProceso() { return fechaProceso; }
}

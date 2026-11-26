package com.mesatech.catalogo.model;

import jakarta.persistence.*;
import java.time.Instant;

/** Resultado del flujo catalogo.prioridades. event_id es unico (idempotencia ante reentregas). */
@Entity
@Table(name = "revision_prioridad", uniqueConstraints = @UniqueConstraint(name = "uk_revision_event", columnNames = "event_id"))
public class RevisionPrioridad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36)
    private String eventId;

    @Column(name = "prioridad_id", nullable = false)
    private Long prioridadId;

    @Column(nullable = false, length = 30)
    private String codigo;

    @Column(name = "nombre_anterior", nullable = false, length = 50)
    private String nombreAnterior;

    @Column(name = "nombre_nuevo", nullable = false, length = 50)
    private String nombreNuevo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ResultadoRevision resultado;

    @Column(name = "fecha_operacion", nullable = false)
    private Instant fechaOperacion;

    @Column(name = "kafka_particion", nullable = false)
    private int kafkaParticion;

    @Column(name = "kafka_offset", nullable = false)
    private long kafkaOffset;

    @Column(name = "fecha_proceso", nullable = false)
    private Instant fechaProceso = Instant.now();

    public RevisionPrioridad() {
    }

    public RevisionPrioridad(String eventId, Long prioridadId, String codigo, String nombreAnterior, String nombreNuevo,
                             ResultadoRevision resultado, Instant fechaOperacion, int kafkaParticion, long kafkaOffset) {
        this.eventId = eventId;
        this.prioridadId = prioridadId;
        this.codigo = codigo;
        this.nombreAnterior = nombreAnterior;
        this.nombreNuevo = nombreNuevo;
        this.resultado = resultado;
        this.fechaOperacion = fechaOperacion;
        this.kafkaParticion = kafkaParticion;
        this.kafkaOffset = kafkaOffset;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public Long getPrioridadId() { return prioridadId; }
    public String getCodigo() { return codigo; }
    public String getNombreAnterior() { return nombreAnterior; }
    public String getNombreNuevo() { return nombreNuevo; }
    public ResultadoRevision getResultado() { return resultado; }
    public Instant getFechaOperacion() { return fechaOperacion; }
    public int getKafkaParticion() { return kafkaParticion; }
    public long getKafkaOffset() { return kafkaOffset; }
    public Instant getFechaProceso() { return fechaProceso; }
}

package com.mesatech.solicitudes.kafka.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/** Contrato del evento "cambio de estado" (topico solicitudes.estados, key = solicitudId). */
public record SolicitudEstadoEvent(
        @NotBlank(message = "eventId es obligatorio")
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                message = "eventId debe ser un UUID")
        String eventId,

        @NotBlank(message = "tipoEvento es obligatorio")
        @Pattern(regexp = "SOLICITUD_ESTADO_CAMBIADO", message = "tipoEvento debe ser SOLICITUD_ESTADO_CAMBIADO")
        String tipoEvento,

        @NotNull(message = "solicitudId es obligatorio")
        @Positive(message = "solicitudId debe ser un entero positivo")
        Long solicitudId,

        @NotBlank(message = "estadoAnterior es obligatorio")
        @Pattern(regexp = "CREADA|ASIGNADA|EN_PROCESO|RESUELTA|CERRADA|CANCELADA",
                message = "estadoAnterior debe ser un estado del ciclo de vida")
        String estadoAnterior,

        @NotBlank(message = "estadoNuevo es obligatorio")
        @Pattern(regexp = "CREADA|ASIGNADA|EN_PROCESO|RESUELTA|CERRADA|CANCELADA",
                message = "estadoNuevo debe ser un estado del ciclo de vida")
        String estadoNuevo,

        @NotBlank(message = "fechaOperacion es obligatoria")
        @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{1,9})?Z$",
                message = "fechaOperacion debe ser fecha ISO-8601 en UTC (terminada en Z)")
        String fechaOperacion) {

    public static final String TIPO = "SOLICITUD_ESTADO_CAMBIADO";

    @JsonIgnore
    @AssertTrue(message = "estadoNuevo debe ser distinto de estadoAnterior")
    public boolean isTransicionReal() {
        return estadoAnterior == null || estadoNuevo == null || !estadoAnterior.equals(estadoNuevo);
    }
}

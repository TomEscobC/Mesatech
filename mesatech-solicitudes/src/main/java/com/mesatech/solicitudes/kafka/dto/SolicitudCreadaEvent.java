package com.mesatech.solicitudes.kafka.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Contrato del evento "solicitud creada" (topico solicitudes.creadas, key = solicitudId). */
public record SolicitudCreadaEvent(
        @NotBlank(message = "eventId es obligatorio")
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                message = "eventId debe ser un UUID")
        String eventId,

        @NotBlank(message = "tipoEvento es obligatorio")
        @Pattern(regexp = "SOLICITUD_CREADA", message = "tipoEvento debe ser SOLICITUD_CREADA")
        String tipoEvento,

        @NotNull(message = "solicitudId es obligatorio")
        @Positive(message = "solicitudId debe ser un entero positivo")
        Long solicitudId,

        @NotBlank(message = "prioridad es obligatoria")
        @Size(max = 20, message = "prioridad admite como maximo 20 caracteres")
        String prioridad,

        @NotBlank(message = "fechaOperacion es obligatoria")
        @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{1,9})?Z$",
                message = "fechaOperacion debe ser fecha ISO-8601 en UTC (terminada en Z)")
        String fechaOperacion) {

    public static final String TIPO = "SOLICITUD_CREADA";
}

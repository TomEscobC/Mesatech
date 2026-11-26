package com.mesatech.catalogo.kafka.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Contrato del evento "cambio de nombre de prioridad" (topico catalogo.prioridades, key = prioridadId). */
public record PrioridadNombreEvent(
        @NotBlank(message = "eventId es obligatorio")
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                message = "eventId debe ser un UUID")
        String eventId,

        @NotBlank(message = "tipoEvento es obligatorio")
        @Pattern(regexp = "PRIORIDAD_NOMBRE_CAMBIADO", message = "tipoEvento debe ser PRIORIDAD_NOMBRE_CAMBIADO")
        String tipoEvento,

        @NotNull(message = "prioridadId es obligatorio")
        @Positive(message = "prioridadId debe ser un entero positivo")
        Long prioridadId,

        @NotBlank(message = "codigo es obligatorio")
        @Size(max = 30, message = "codigo admite como maximo 30 caracteres")
        String codigo,

        @NotBlank(message = "nombreAnterior es obligatorio")
        @Size(max = 50, message = "nombreAnterior admite como maximo 50 caracteres")
        String nombreAnterior,

        @NotBlank(message = "nombreNuevo es obligatorio")
        @Size(max = 50, message = "nombreNuevo admite como maximo 50 caracteres")
        String nombreNuevo,

        @NotBlank(message = "fechaOperacion es obligatoria")
        @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{1,9})?Z$",
                message = "fechaOperacion debe ser fecha ISO-8601 en UTC (terminada en Z)")
        String fechaOperacion) {

    public static final String TIPO = "PRIORIDAD_NOMBRE_CAMBIADO";

    @JsonIgnore
    @AssertTrue(message = "nombreNuevo debe ser distinto de nombreAnterior")
    public boolean isNombreModificado() {
        return nombreAnterior == null || nombreNuevo == null || !nombreAnterior.equals(nombreNuevo);
    }
}

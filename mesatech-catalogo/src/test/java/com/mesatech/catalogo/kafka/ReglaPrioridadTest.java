package com.mesatech.catalogo.kafka;

import com.mesatech.catalogo.kafka.dto.PrioridadNombreEvent;
import com.mesatech.catalogo.model.ResultadoRevision;
import com.mesatech.catalogo.service.RevisionPrioridadService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static com.mesatech.catalogo.model.ResultadoRevision.*;
import static org.junit.jupiter.api.Assertions.*;

class ReglaPrioridadTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void soloMayusculasOEspaciosEsCorreccionDeFormato() {
        assertEquals(CORRECCION_FORMATO, RevisionPrioridadService.clasificar("Alta", "ALTA"));
        assertEquals(CORRECCION_FORMATO, RevisionPrioridadService.clasificar("Alta", "  alta "));
        assertEquals(CORRECCION_FORMATO, RevisionPrioridadService.clasificar("Muy alta", "muy   ALTA"));
    }

    @Test
    void cualquierOtroCambioRequiereRevision() {
        assertEquals(REQUIERE_REVISION, RevisionPrioridadService.clasificar("Alta", "Muy alta"));
        assertEquals(REQUIERE_REVISION, RevisionPrioridadService.clasificar("Crítica", "Critica"));
    }

    @Test
    void contratoValidoPasaYNombreLargoSeRechaza() {
        var ok = new PrioridadNombreEvent("d4e5f6a7-b8c9-4d0e-8f1a-2b3c4d5e6f7a", PrioridadNombreEvent.TIPO, 3L, "ALTA", "Alta", "Muy alta", "2026-11-26T14:30:00Z");
        assertTrue(validator.validate(ok).isEmpty());
        var largo = new PrioridadNombreEvent("d4e5f6a7-b8c9-4d0e-8f1a-2b3c4d5e6f7a", PrioridadNombreEvent.TIPO, 3L, "ALTA", "Alta", "x".repeat(60), "2026-11-26T14:30:00Z");
        assertEquals(Set.of("nombreNuevo"), validator.validate(largo).stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet()));
    }
}

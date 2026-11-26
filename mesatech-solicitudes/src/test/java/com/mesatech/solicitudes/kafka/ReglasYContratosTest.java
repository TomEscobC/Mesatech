package com.mesatech.solicitudes.kafka;

import com.mesatech.solicitudes.kafka.dto.SolicitudCreadaEvent;
import com.mesatech.solicitudes.kafka.dto.SolicitudEstadoEvent;
import com.mesatech.solicitudes.model.DecisionAtencion;
import com.mesatech.solicitudes.repository.SeguimientoCreacionRepository;
import com.mesatech.solicitudes.repository.SeguimientoEstadoRepository;
import com.mesatech.solicitudes.service.SeguimientoService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class ReglasYContratosTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private final SeguimientoService servicio = new SeguimientoService(
            Mockito.mock(SeguimientoCreacionRepository.class), Mockito.mock(SeguimientoEstadoRepository.class), "ALTA,CRITICA");

    @Test
    void prioridadAltaOCriticaEsAtencionPreferente() {
        assertEquals(DecisionAtencion.ATENCION_PREFERENTE, servicio.clasificarCreacion("Alta"));
        assertEquals(DecisionAtencion.ATENCION_PREFERENTE, servicio.clasificarCreacion(" alta "));
        assertEquals(DecisionAtencion.ATENCION_PREFERENTE, servicio.clasificarCreacion("Crítica"));
    }

    @Test
    void otrasPrioridadesSonAtencionNormal() {
        assertEquals(DecisionAtencion.ATENCION_NORMAL, servicio.clasificarCreacion("Media"));
        assertEquals(DecisionAtencion.ATENCION_NORMAL, servicio.clasificarCreacion("Baja"));
    }

    @Test
    void resueltaOCerradaSalenDeAtencion() {
        assertEquals(DecisionAtencion.SALE_DE_ATENCION, SeguimientoService.clasificarEstado("RESUELTA"));
        assertEquals(DecisionAtencion.SALE_DE_ATENCION, SeguimientoService.clasificarEstado("CERRADA"));
        assertEquals(DecisionAtencion.CONTINUA_EN_SEGUIMIENTO, SeguimientoService.clasificarEstado("EN_PROCESO"));
        assertEquals(DecisionAtencion.CONTINUA_EN_SEGUIMIENTO, SeguimientoService.clasificarEstado("CANCELADA"));
    }

    @Test
    void contratoCreadaValidoPasa() {
        var ev = new SolicitudCreadaEvent("3f1b2c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d", SolicitudCreadaEvent.TIPO, 101L, "Alta", "2026-11-26T14:05:00Z");
        assertTrue(validator.validate(ev).isEmpty());
    }

    @Test
    void contratoCreadaConIdNegativoSeRechazaConCampoYMotivo() {
        var ev = new SolicitudCreadaEvent("3f1b2c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d", SolicitudCreadaEvent.TIPO, -5L, "Alta", "2026-11-26T14:05:00Z");
        Set<String> campos = validator.validate(ev).stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
        assertEquals(Set.of("solicitudId"), campos);
    }

    @Test
    void contratoEstadoRechazaEstadoFueraDelCicloYTransicionNula() {
        var fuera = new SolicitudEstadoEvent("9c0d1e2f-3a4b-4c5d-8e6f-7a8b9c0d1e2f", SolicitudEstadoEvent.TIPO, 101L, "EN_PROCESO", "TERMINADA", "2026-11-26T14:21:00Z");
        assertEquals(Set.of("estadoNuevo"), validator.validate(fuera).stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet()));
        var igual = new SolicitudEstadoEvent("9c0d1e2f-3a4b-4c5d-8e6f-7a8b9c0d1e2f", SolicitudEstadoEvent.TIPO, 101L, "CREADA", "CREADA", "2026-11-26T14:21:00Z");
        assertFalse(validator.validate(igual).isEmpty());
    }
}

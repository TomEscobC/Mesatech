package com.mesatech.catalogo.kafka;

import com.mesatech.catalogo.kafka.dto.PrioridadNombreEvent;
import com.mesatech.catalogo.service.RevisionPrioridadService;
import com.mesatech.catalogo.service.RevisionPrioridadService.Aplicado;
import jakarta.validation.Valid;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/** Consumidor de catalogo.prioridades (grupo propio, concurrency 3 = una particion por hilo). */
@Component
public class PrioridadKafkaListener {

    private final RevisionPrioridadService servicio;
    private final long demoraMs;

    public PrioridadKafkaListener(RevisionPrioridadService servicio,
                                  @Value("${app.kafka.simulated-delay-ms.prioridades:0}") long demoraMs) {
        this.servicio = servicio;
        this.demoraMs = demoraMs;
    }

    @KafkaListener(id = "prioridades", topics = "${app.kafka.topics.prioridades}", groupId = "${app.kafka.groups.prioridades}",
            concurrency = "${app.kafka.concurrency:3}",
            properties = "spring.json.value.default.type=com.mesatech.catalogo.kafka.dto.PrioridadNombreEvent")
    public void onCambioNombre(@Payload @Valid PrioridadNombreEvent ev,
                               @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
                               @Header(KafkaHeaders.OFFSET) long offset,
                               @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String key,
                               @Header(KafkaHeaders.RECEIVED_TOPIC) String topico,
                               @Header(KafkaHeaders.GROUP_ID) String grupo) {
        if (demoraMs > 0) {
            try {
                Thread.sleep(demoraMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        Aplicado r = servicio.registrar(ev, particion, offset);
        String resultado = r.duplicado() ? "DUPLICADO_IGNORADO" : "PROCESADO_" + r.resultado();
        OperacionLog.registrar(Level.INFO, grupo, topico, particion, offset, key, ev.eventId(), resultado, null, null,
                "Evento aplicado y guardado en RDS Catalogo: prioridadId=" + ev.prioridadId() + " codigo=" + ev.codigo()
                        + " resultado=" + r.resultado());
    }
}

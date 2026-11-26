package com.mesatech.solicitudes.kafka;

import com.mesatech.solicitudes.kafka.dto.SolicitudCreadaEvent;
import com.mesatech.solicitudes.kafka.dto.SolicitudEstadoEvent;
import com.mesatech.solicitudes.service.SeguimientoService;
import com.mesatech.solicitudes.service.SeguimientoService.Aplicado;
import com.mesatech.solicitudes.service.SeguimientoService.Resultado;
import jakarta.validation.Valid;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumidores Kafka de ms-solicitudes. Cada topico tiene su propio grupo (asi el lag se mide por topico) y
 * concurrency = app.kafka.concurrency (3 = una particion por hilo). El DTO llega tipado y validado: si no cumple el
 * contrato el listener no se ejecuta (ver KafkaConfig / RechazoRecoverer). El ack es por registro y ocurre solo
 * despues de guardar en el RDS.
 * app.kafka.simulated-delay-ms.* solo se usa para reproducir el incidente de lag; en operacion normal vale 0.
 */
@Component
public class SolicitudKafkaListeners {

    private final SeguimientoService seguimiento;
    private final long demoraCreadasMs;
    private final long demoraEstadosMs;

    public SolicitudKafkaListeners(SeguimientoService seguimiento,
                                   @Value("${app.kafka.simulated-delay-ms.creadas:0}") long demoraCreadasMs,
                                   @Value("${app.kafka.simulated-delay-ms.estados:0}") long demoraEstadosMs) {
        this.seguimiento = seguimiento;
        this.demoraCreadasMs = demoraCreadasMs;
        this.demoraEstadosMs = demoraEstadosMs;
    }

    @KafkaListener(id = "creadas", topics = "${app.kafka.topics.creadas}", groupId = "${app.kafka.groups.creadas}",
            concurrency = "${app.kafka.concurrency:3}",
            properties = "spring.json.value.default.type=com.mesatech.solicitudes.kafka.dto.SolicitudCreadaEvent")
    public void onCreada(@Payload @Valid SolicitudCreadaEvent ev,
                         @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
                         @Header(KafkaHeaders.OFFSET) long offset,
                         @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String key,
                         @Header(KafkaHeaders.RECEIVED_TOPIC) String topico,
                         @Header(KafkaHeaders.GROUP_ID) String grupo) {
        dormir(demoraCreadasMs);
        Aplicado r = seguimiento.registrarCreacion(ev, particion, offset);
        registrar(grupo, topico, particion, offset, key, ev.eventId(), r,
                "solicitudId=" + ev.solicitudId() + " prioridad=" + ev.prioridad());
    }

    @KafkaListener(id = "estados", topics = "${app.kafka.topics.estados}", groupId = "${app.kafka.groups.estados}",
            concurrency = "${app.kafka.concurrency:3}",
            properties = "spring.json.value.default.type=com.mesatech.solicitudes.kafka.dto.SolicitudEstadoEvent")
    public void onEstado(@Payload @Valid SolicitudEstadoEvent ev,
                         @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
                         @Header(KafkaHeaders.OFFSET) long offset,
                         @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String key,
                         @Header(KafkaHeaders.RECEIVED_TOPIC) String topico,
                         @Header(KafkaHeaders.GROUP_ID) String grupo) {
        dormir(demoraEstadosMs);
        Aplicado r = seguimiento.registrarEstado(ev, particion, offset);
        registrar(grupo, topico, particion, offset, key, ev.eventId(), r,
                "solicitudId=" + ev.solicitudId() + " " + ev.estadoAnterior() + "->" + ev.estadoNuevo());
    }

    private void registrar(String grupo, String topico, int particion, long offset, String key, String eventId,
                           Aplicado r, String detalle) {
        String resultado = r.resultado() == Resultado.PROCESADO ? "PROCESADO_" + r.decision() : "DUPLICADO_IGNORADO";
        OperacionLog.registrar(Level.INFO, grupo, topico, particion, offset, key, eventId, resultado, null, null,
                "Evento aplicado y guardado en RDS Solicitudes: " + detalle + " decision=" + r.decision());
    }

    private static void dormir(long ms) {
        if (ms > 0) {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}

package com.mesatech.solicitudes.kafka;

import com.mesatech.solicitudes.kafka.dto.SolicitudCreadaEvent;
import com.mesatech.solicitudes.kafka.dto.SolicitudEstadoEvent;
import com.mesatech.solicitudes.model.EstadoSolicitud;
import com.mesatech.solicitudes.model.Solicitud;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.UUID;

/**
 * Productor Kafka de ms-solicitudes. El evento nace de la operacion de negocio y se envia DESPUES del commit,
 * asi nunca se publica algo que la base no guardo. La key es el id de la solicitud: todos los eventos de una misma
 * solicitud caen en la misma particion y se leen en orden.
 * Si el envio falla despues del commit, la operacion ya esta guardada: el fallo se registra y queda sin evento
 * (misma limitacion documentada en la EP2; un outbox con reintentos la cerraria).
 */
@Component
public class SolicitudEventPublisher {

    private static final String SERVICIO_GRUPO = "productor-solicitudes";

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String topicoCreadas;
    private final String topicoEstados;

    public SolicitudEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                   @Value("${app.kafka.topics.creadas}") String topicoCreadas,
                                   @Value("${app.kafka.topics.estados}") String topicoEstados) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicoCreadas = topicoCreadas;
        this.topicoEstados = topicoEstados;
    }

    public void publicarCreada(Solicitud s) {
        SolicitudCreadaEvent ev = new SolicitudCreadaEvent(UUID.randomUUID().toString(), SolicitudCreadaEvent.TIPO,
                s.getId(), s.getPrioridad(), Instant.now().toString());
        trasCommit(() -> enviar(topicoCreadas, String.valueOf(s.getId()), ev.eventId(), ev));
    }

    public void publicarEstado(Long solicitudId, EstadoSolicitud anterior, EstadoSolicitud nuevo) {
        SolicitudEstadoEvent ev = new SolicitudEstadoEvent(UUID.randomUUID().toString(), SolicitudEstadoEvent.TIPO,
                solicitudId, anterior.name(), nuevo.name(), Instant.now().toString());
        trasCommit(() -> enviar(topicoEstados, String.valueOf(solicitudId), ev.eventId(), ev));
    }

    private void trasCommit(Runnable envio) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    envio.run();
                }
            });
        } else {
            envio.run();
        }
    }

    private void enviar(String topico, String key, String eventId, Object evento) {
        try {
            kafkaTemplate.send(topico, key, evento).whenComplete((SendResult<String, Object> r, Throwable ex) -> {
                if (ex == null) {
                    OperacionLog.registrar(Level.INFO, SERVICIO_GRUPO, topico, r.getRecordMetadata().partition(),
                            r.getRecordMetadata().offset(), key, eventId, "ENVIO_CONFIRMADO", null, null,
                            "Evento enviado y confirmado por Kafka");
                } else {
                    OperacionLog.registrar(Level.ERROR, SERVICIO_GRUPO, topico, null, null, key, eventId,
                            "ENVIO_FALLIDO", null, ex.getClass().getSimpleName(), "Fallo al enviar el evento a Kafka");
                }
            });
        } catch (Exception ex) {
            OperacionLog.registrar(Level.ERROR, SERVICIO_GRUPO, topico, null, null, key, eventId,
                    "ENVIO_FALLIDO", null, ex.getClass().getSimpleName(), "Fallo al enviar el evento a Kafka");
        }
    }
}

package com.mesatech.catalogo.kafka;

import com.mesatech.catalogo.kafka.dto.PrioridadNombreEvent;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.UUID;

/** Productor de ms-catalogo: publica el cambio de nombre de una prioridad despues del commit. Key = prioridadId. */
@Component
public class PrioridadEventPublisher {

    private static final String GRUPO = "productor-catalogo";

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String topico;

    public PrioridadEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                   @Value("${app.kafka.topics.prioridades}") String topico) {
        this.kafkaTemplate = kafkaTemplate;
        this.topico = topico;
    }

    public void publicarCambioNombre(Long prioridadId, String codigo, String anterior, String nuevo) {
        PrioridadNombreEvent ev = new PrioridadNombreEvent(UUID.randomUUID().toString(), PrioridadNombreEvent.TIPO,
                prioridadId, codigo, anterior, nuevo, Instant.now().toString());
        Runnable envio = () -> enviar(String.valueOf(prioridadId), ev);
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

    private void enviar(String key, PrioridadNombreEvent ev) {
        try {
            kafkaTemplate.send(topico, key, ev).whenComplete((SendResult<String, Object> r, Throwable ex) -> {
                if (ex == null) {
                    OperacionLog.registrar(Level.INFO, GRUPO, topico, r.getRecordMetadata().partition(),
                            r.getRecordMetadata().offset(), key, ev.eventId(), "ENVIO_CONFIRMADO", null, null,
                            "Evento enviado y confirmado por Kafka");
                } else {
                    OperacionLog.registrar(Level.ERROR, GRUPO, topico, null, null, key, ev.eventId(),
                            "ENVIO_FALLIDO", null, ex.getClass().getSimpleName(), "Fallo al enviar el evento a Kafka");
                }
            });
        } catch (Exception ex) {
            OperacionLog.registrar(Level.ERROR, GRUPO, topico, null, null, key, ev.eventId(),
                    "ENVIO_FALLIDO", null, ex.getClass().getSimpleName(), "Fallo al enviar el evento a Kafka");
        }
    }
}

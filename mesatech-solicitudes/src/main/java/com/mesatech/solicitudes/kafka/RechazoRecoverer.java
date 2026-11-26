package com.mesatech.solicitudes.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.ListenerExecutionFailedException;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.stereotype.Component;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;

import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

/** Registra el rechazo (campo y motivo) y desvia el evento a mesatech.errores, en la misma particion de origen. */
@Component
public class RechazoRecoverer implements ConsumerRecordRecoverer {

    private final KafkaTemplate<String, String> plantilla;
    private final String topicoErrores;
    private final ObjectMapper mapper;

    public RechazoRecoverer(KafkaTemplate<String, String> erroresKafkaTemplate, ObjectMapper mapper,
                            @Value("${app.kafka.topics.errores}") String topicoErrores) {
        this.plantilla = erroresKafkaTemplate;
        this.topicoErrores = topicoErrores;
        this.mapper = mapper;
    }

    @Override
    public void accept(ConsumerRecord<?, ?> record, Exception ex) {
        Throwable causa = ex instanceof ListenerExecutionFailedException && ex.getCause() != null ? ex.getCause() : ex;
        String grupo = ex instanceof ListenerExecutionFailedException l ? l.getGroupId() : null;
        String campo = null;
        String motivo;
        String resultado;
        if (causa instanceof MethodArgumentNotValidException v) {
            resultado = "RECHAZADO_VALIDACION";
            campo = v.getBindingResult().getAllErrors().stream().map(RechazoRecoverer::nombreCampo).collect(Collectors.joining(","));
            motivo = v.getBindingResult().getAllErrors().stream().map(ObjectError::getDefaultMessage).collect(Collectors.joining("; "));
        } else {
            resultado = "ERROR_TRANSITORIO_AGOTADO";
            motivo = causa.getClass().getSimpleName();
        }
        String key = record.key() == null ? null : String.valueOf(record.key());
        OperacionLog.registrar(Level.WARN, grupo, record.topic(), record.partition(), record.offset(), key,
                eventIdDe(record.value()), resultado, campo, motivo,
                "Evento no procesado; sin escritura de negocio. Desviado a " + topicoErrores);

        ProducerRecord<String, String> envio = new ProducerRecord<>(topicoErrores, record.partition(), key,
                aTexto(record.value()));
        envio.headers().add(new RecordHeader("origen-topico", record.topic().getBytes(StandardCharsets.UTF_8)));
        envio.headers().add(new RecordHeader("origen-offset", String.valueOf(record.offset()).getBytes(StandardCharsets.UTF_8)));
        envio.headers().add(new RecordHeader("motivo", String.valueOf(motivo).getBytes(StandardCharsets.UTF_8)));
        plantilla.send(envio);
    }

    private String aTexto(Object valor) {
        if (valor == null || valor instanceof String) {
            return (String) valor;
        }
        try {
            return mapper.writeValueAsString(valor);
        } catch (Exception e) {
            return String.valueOf(valor);
        }
    }

    private static String nombreCampo(ObjectError e) {
        return e instanceof FieldError f ? f.getField() : e.getObjectName();
    }

    /** El valor llega ya convertido al DTO; se lee eventId por reflexion ligera sin acoplarse a cada tipo. */
    private static String eventIdDe(Object valor) {
        if (valor == null) {
            return null;
        }
        try {
            return String.valueOf(valor.getClass().getMethod("eventId").invoke(valor));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}

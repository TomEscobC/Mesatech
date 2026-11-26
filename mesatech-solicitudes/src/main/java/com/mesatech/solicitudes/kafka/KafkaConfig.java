package com.mesatech.solicitudes.kafka;

import jakarta.validation.Validator;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListenerConfigurer;
import org.springframework.kafka.config.KafkaListenerEndpointRegistrar;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class KafkaConfig implements KafkaListenerConfigurer {

    private final Validator validator;

    public KafkaConfig(Validator validator) {
        this.validator = validator;
    }

    /** El listener valida el DTO tipado (Bean Validation) antes de ejecutar la regla. */
    @Override
    public void configureKafkaListeners(KafkaListenerEndpointRegistrar registrar) {
        registrar.setValidator(new SpringValidatorAdapter(validator));
    }

    // --- Topicos: exactamente 3 particiones (el broker tiene la creacion automatica desactivada) ---
    @Bean
    NewTopic topicoCreadas(@Value("${app.kafka.topics.creadas}") String nombre) {
        return TopicBuilder.name(nombre).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic topicoEstados(@Value("${app.kafka.topics.estados}") String nombre) {
        return TopicBuilder.name(nombre).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic topicoErrores(@Value("${app.kafka.topics.errores}") String nombre) {
        return TopicBuilder.name(nombre).partitions(3).replicas(1).build();
    }

    /** Plantilla principal (JSON). Se declara explicitamente porque la plantilla de errores desactiva la autoconfigurada. */
    @Bean
    KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    /** Plantilla de texto para el topico de errores: guarda el payload rechazado tal como llego. */
    @Bean
    KafkaTemplate<String, String> erroresKafkaTemplate(KafkaProperties props) {
        Map<String, Object> cfg = new HashMap<>(props.buildProducerProperties(null));
        cfg.put("key.serializer", StringSerializer.class);
        cfg.put("value.serializer", StringSerializer.class);
        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(cfg));
    }

    /**
     * Estrategia de errores:
     *  - datos invalidos (validacion del DTO): sin reintento; se registra campo y motivo y el evento va a mesatech.errores.
     *  - fallos transitorios (p. ej. RDS no disponible): 3 reintentos espaciados 1 s; si se agotan, mesatech.errores.
     * En ambos casos el offset avanza, asi el siguiente evento de la misma key se procesa.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(RechazoRecoverer recoverer,
                                          @Value("${app.kafka.retry.attempts:3}") long intentos,
                                          @Value("${app.kafka.retry.interval-ms:1000}") long intervaloMs) {
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, new FixedBackOff(intervaloMs, intentos));
        handler.addNotRetryableExceptions(MethodArgumentNotValidException.class, IllegalArgumentException.class);
        return handler;
    }
}

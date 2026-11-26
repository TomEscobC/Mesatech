package com.mesatech.solicitudes.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;

/**
 * Registro operativo (logs/operacion.jsonl): cada llamada emite una linea JSON con grupo, topico, particion, offset,
 * key, eventId y resultado. Nunca recibe tokens, contrasenas ni datos personales.
 */
public final class OperacionLog {

    private static final Logger LOG = LoggerFactory.getLogger("operacion");

    private OperacionLog() {
    }

    public static void registrar(Level nivel, String grupo, String topico, Integer particion, Long offset,
                                 String key, String eventId, String resultado, String campo, String motivo, String mensaje) {
        try {
            put("grupo", grupo);
            put("topico", topico);
            put("particion", particion);
            put("offset", offset);
            put("key", key);
            put("eventId", eventId);
            put("resultado", resultado);
            put("campo", campo);
            put("motivo", motivo);
            LOG.atLevel(nivel).log(mensaje);
        } finally {
            MDC.clear();
        }
    }

    private static void put(String clave, Object valor) {
        if (valor != null) {
            MDC.put(clave, String.valueOf(valor));
        }
    }
}

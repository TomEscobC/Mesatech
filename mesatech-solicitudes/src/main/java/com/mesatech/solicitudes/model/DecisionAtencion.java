package com.mesatech.solicitudes.model;

/** Resultado de las reglas de seguimiento aplicadas por los consumidores Kafka. */
public enum DecisionAtencion {
    ATENCION_PREFERENTE,
    ATENCION_NORMAL,
    SALE_DE_ATENCION,
    CONTINUA_EN_SEGUIMIENTO
}

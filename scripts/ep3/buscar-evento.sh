#!/usr/bin/env bash
# EP3 · reconstruye un caso a partir de un eventId (o de los 8 primeros caracteres): log del productor y del consumidor + fila en RDS.
# Uso: bash scripts/ep3/buscar-evento.sh <eventId|prefijo>
. "$(dirname "$0")/entorno.sh"
E=${1:?uso: buscar-evento.sh <eventId|prefijo>}
echo "===== Busqueda del evento $E ====="; ahora
echo "-- ms-solicitudes (EC2-B): grep $E logs/operacion.jsonl"; log_de B "$E" | fmt_log
echo "-- ms-catalogo (EC2-A):    grep $E logs/operacion.jsonl"; log_de A "$E" | fmt_log
echo "-- RDS Solicitudes"
sql_sol "SELECT 'seguimiento_creacion' AS tabla, solicitud_id AS entidad, decision AS resultado, kafka_particion AS part, kafka_offset AS off, fecha_proceso FROM seguimiento_creacion WHERE event_id LIKE '$E%' UNION ALL SELECT 'seguimiento_estado', solicitud_id, CONCAT(estado_anterior,'->',estado_nuevo,' ',decision), kafka_particion, kafka_offset, fecha_proceso FROM seguimiento_estado WHERE event_id LIKE '$E%';"
echo "-- RDS Catalogo"
sql_cat "SELECT 'revision_prioridad' AS tabla, prioridad_id AS entidad, CONCAT(nombre_anterior,' -> ',nombre_nuevo,' ',resultado) AS resultado, kafka_particion AS part, kafka_offset AS off, fecha_proceso FROM revision_prioridad WHERE event_id LIKE '$E%';"

#!/usr/bin/env bash
# EP3 · prueba de validacion por topico: DTO invalido y despues valido con la MISMA key.
# Uso: bash scripts/ep3/validacion.sh creadas | estados | prioridades
# Publica los JSON de infrastructure/kafka/ejemplos (con eventId nuevo en cada ejecucion) usando el productor de consola de Kafka.
. "$(dirname "$0")/entorno.sh"
EJ="$(cd "$(dirname "$0")/../../infrastructure/kafka/ejemplos" && pwd)"
U(){ python3 -c 'import uuid;print(uuid.uuid4())'; }
# compacta un JSON de ejemplo en una linea con un eventId nuevo
nuevo(){ python3 -c 'import json,sys;d=json.load(open(sys.argv[1]));d["eventId"]=sys.argv[2];print(json.dumps(d,ensure_ascii=False,separators=(",",":")))' "$1" "$2"; }
enviar(){ # topico key json
  printf '%s|%s\n' "$2" "$3" | $S ubuntu@$C "docker exec -i kafka kafka-console-producer --bootstrap-server localhost:29092 --topic $1 --property parse.key=true --property 'key.separator=|'" 2>&1 | grep -v "^$"; }

case "${1:-}" in
creadas)     T=solicitudes.creadas;    H=B; KEY=900; ARCH=solicitudes.creadas; FILA(){ sql_sol "SELECT solicitud_id, prioridad, decision, kafka_particion AS part, kafka_offset AS off, LEFT(event_id,8) AS event FROM seguimiento_creacion WHERE event_id='$1';"; };;
estados)     T=solicitudes.estados;    H=B; KEY=901; ARCH=solicitudes.estados;  FILA(){ sql_sol "SELECT solicitud_id AS sol, estado_anterior, estado_nuevo, decision, kafka_particion AS part, kafka_offset AS off FROM seguimiento_estado WHERE event_id='$1';"; };;
prioridades) T=catalogo.prioridades;   H=A; KEY=903; ARCH=catalogo.prioridades; FILA(){ sql_cat "SELECT prioridad_id AS id, nombre_nuevo, resultado, kafka_particion AS part, kafka_offset AS off FROM revision_prioridad WHERE event_id='$1';"; };;
*) echo "uso: bash scripts/ep3/validacion.sh creadas | estados | prioridades"; exit 1;; esac

EV_BAD=$(U); EV_OK=$(U)
echo "===== [EP3] Validacion del DTO en el listener · topico $T · key=$KEY ====="; ahora
echo; echo "1) Evento INVALIDO ($ARCH.invalido.json): JSON bien formado con un valor que infringe el contrato"
BAD=$(nuevo "$EJ/$ARCH.invalido.json" "$EV_BAD"); echo "$BAD" | cut -c1-230
enviar $T $KEY "$BAD"; sleep 5
echo; echo "-- log operativo: el listener rechaza con campo y motivo"
log_de $H "$EV_BAD" | fmt_log
echo; echo "-- RDS: el evento invalido NO genera escritura de negocio (0 filas)"
if FILA $EV_BAD | grep -q "^|"; then echo "ATENCION: se encontro una fila para el evento invalido"; else echo "filas encontradas: 0"; fi
echo; echo "-- mesatech.errores: el rechazo queda disponible para produccion (particion de origen, motivo en cabecera)"
$S ubuntu@$C "docker exec kafka kafka-console-consumer --bootstrap-server localhost:29092 --topic mesatech.errores --from-beginning --timeout-ms 6000 --property print.key=true --property print.partition=true --property print.headers=true 2>/dev/null" | grep "$EV_BAD" | cut -c1-260 | head -2

echo; echo "2) Evento VALIDO con la MISMA key ($ARCH.valido.json): se procesa a continuacion"
OK=$(nuevo "$EJ/$ARCH.valido.json" "$EV_OK"); echo "$OK" | cut -c1-230
enviar $T $KEY "$OK"; sleep 5
echo; echo "-- log operativo"
log_de $H "$EV_OK" | fmt_log
echo; echo "-- RDS: el evento valido SI se guardo"
FILA $EV_OK

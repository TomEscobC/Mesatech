#!/usr/bin/env bash
# EP3 · prueba de los tres flujos con los dos resultados de cada regla.
# Uso: bash scripts/ep3/flujos.sh creadas | estados | prioridades
# Las operaciones se hacen sobre el microservicio propietario (desde la EC2-A, que es la unica con acceso a EC2-B:8081).
. "$(dirname "$0")/entorno.sh"
MS_SOL="http://$PB:8081"; MS_CAT="http://localhost:8082"
J='Content-Type: application/json'
http(){ $S ubuntu@$A "$*"; }
traza_sol(){ echo "-- log operativo (key=$1)"; log_de B "\"key\":\"$1\"" | fmt_log; }

case "${1:-}" in
creadas)
  echo "===== [EP3] Flujo 1 · solicitudes.creadas: atencion preferente vs normal ====="; ahora
  for P in Alta Media; do
    T="EP3-creada-$P-$(date +%H%M%S)"
    echo; echo "\$ POST /v1/solicitudes  prioridad=$P  titulo=$T"
    R=$(http "curl -s -X POST $MS_SOL/v1/solicitudes -H '$J' -d '{\"titulo\":\"$T\",\"descripcion\":\"Prueba EP3\",\"categoria\":\"Hardware\",\"prioridad\":\"$P\",\"usuarioSolicitante\":\"prueba.ep3@test.cl\"}'")
    ID=$(echo "$R" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])'); echo "solicitud creada: id=$ID"
    sleep 4; traza_sol "$ID"
    echo "-- RDS Solicitudes · seguimiento_creacion"
    sql_sol "SELECT solicitud_id, prioridad, decision, kafka_particion AS part, kafka_offset AS off, LEFT(event_id,8) AS event FROM seguimiento_creacion WHERE solicitud_id=$ID;"
  done;;
estados)
  echo "===== [EP3] Flujo 2 · solicitudes.estados: sale de atencion vs continua en seguimiento ====="; ahora
  T="EP3-estados-$(date +%H%M%S)"
  R=$(http "curl -s -X POST $MS_SOL/v1/solicitudes -H '$J' -d '{\"titulo\":\"$T\",\"descripcion\":\"Prueba EP3\",\"categoria\":\"Software\",\"prioridad\":\"Media\",\"usuarioSolicitante\":\"prueba.ep3@test.cl\"}'")
  ID=$(echo "$R" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])'); echo "solicitud creada para la prueba: id=$ID"
  step(){ echo; echo "\$ $1"; http "curl -s -o /dev/null -w 'HTTP %{http_code}\n' -X PUT $MS_SOL/v1/solicitudes/$ID/$2 -H '$J' -d '$3'"; sleep 2; }
  step "PUT /asignar  (CREADA -> ASIGNADA)"            asignar '{"usuarioOperador":"operador1","asignadoPor":"admin"}'
  step "PUT /estado   (ASIGNADA -> EN_PROCESO)"        estado  '{"nuevoEstado":"EN_PROCESO","usuario":"operador1"}'
  step "PUT /estado   (EN_PROCESO -> RESUELTA)"        estado  '{"nuevoEstado":"RESUELTA","usuario":"operador1"}'
  step "PUT /estado   (RESUELTA -> CERRADA)"           estado  '{"nuevoEstado":"CERRADA","usuario":"operador1"}'
  sleep 3; traza_sol "$ID"
  echo "-- RDS Solicitudes · seguimiento_estado (orden de llegada; misma key = misma particion, offsets crecientes)"
  sql_sol "SELECT solicitud_id AS sol, estado_anterior, estado_nuevo, decision, kafka_particion AS part, kafka_offset AS off FROM seguimiento_estado WHERE solicitud_id=$ID ORDER BY kafka_offset;";;
prioridades)
  echo "===== [EP3] Flujo 3 · catalogo.prioridades: correccion de formato vs requiere revision ====="; ahora
  COD="EP3$(date +%H%M%S)"
  PJ=$(http "curl -s -X POST $MS_CAT/v1/catalogo/prioridades -H '$J' -d '{\"codigo\":\"$COD\",\"nombre\":\"Prioridad Prueba\",\"nivel\":2,\"tiempoResolucionHoras\":12,\"colorHex\":\"#336699\",\"activo\":true}'")
  PID=$(echo "$PJ" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])'); echo "prioridad de prueba creada: id=$PID codigo=$COD nombre='Prioridad Prueba'"
  ren(){ echo; echo "\$ PUT /v1/catalogo/prioridades/$PID  nombre: '$1'"; http "curl -s -o /dev/null -w 'HTTP %{http_code}\n' -X PUT $MS_CAT/v1/catalogo/prioridades/$PID -H '$J' -d '{\"codigo\":\"$COD\",\"nombre\":\"$1\",\"nivel\":2,\"tiempoResolucionHoras\":12,\"colorHex\":\"#336699\",\"activo\":true}'"; sleep 3; }
  ren "PRIORIDAD   PRUEBA"       # solo mayusculas y espacios
  ren "Prioridad Urgente"        # cambio real de nombre
  echo; echo "-- log operativo (key=$PID)"; log_de A "\"key\":\"$PID\"" | fmt_log
  echo "-- RDS Catalogo · revision_prioridad"
  sql_cat "SELECT prioridad_id AS id, nombre_anterior, nombre_nuevo, resultado, kafka_particion AS part, kafka_offset AS off FROM revision_prioridad WHERE prioridad_id=$PID ORDER BY kafka_offset;";;
*) echo "uso: bash scripts/ep3/flujos.sh creadas | estados | prioridades";;
esac

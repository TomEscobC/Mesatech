#!/usr/bin/env bash
# EP3 · verificacion previa a la presentacion: servicios, brokers, topicos, grupos, bases y API Gateway.
# Uso: bash scripts/ep3/verificar-todo.sh
. "$(dirname "$0")/entorno.sh"
ok(){ printf '  [OK]  %s\n' "$*"; }; mal(){ printf '  [FALLA] %s\n' "$*"; FALLAS=1; }
FALLAS=0; echo "===== Verificacion EP3 ====="; ahora
echo "1) EC2 y servicios (systemd)"
for h in "A:$A:catalogo bff" "B:$B:solicitudes"; do IFS=: read -r n ip sv <<<"$h"
  for s in $sv; do r=$($S -o ConnectTimeout=8 ubuntu@$ip "systemctl is-active mesatech-$s" 2>/dev/null) && [ "$r" = active ] && ok "EC2-$n mesatech-$s activo" || mal "EC2-$n mesatech-$s ($r)"; done; done
echo "2) EC2-C: contenedores"
$S -o ConnectTimeout=8 ubuntu@$C "docker ps --format '{{.Names}} {{.Status}}'" 2>/dev/null | while read -r l; do echo "  $l"; done
echo "3) Topicos Kafka (3 particiones)"
for t in solicitudes.creadas solicitudes.estados catalogo.prioridades mesatech.errores; do
  n=$(kafka_cli kafka-topics --bootstrap-server localhost:29092 --describe --topic $t 2>/dev/null | head -1 | grep -o "PartitionCount: [0-9]*" | cut -d' ' -f2)
  [ "$n" = 3 ] && ok "$t: 3 particiones" || mal "$t: particiones=$n"; done
echo "4) Grupos de consumidores (3 particiones asignadas)"
for g in mesatech-solicitudes-creadas mesatech-solicitudes-estados mesatech-catalogo-prioridades; do
  n=$(kafka_cli kafka-consumer-groups --bootstrap-server localhost:29092 --describe --group $g --members 2>/dev/null | awk '$5 ~ /^[0-9]+$/{s+=$5} END{print s+0}')
  [ "$n" = 3 ] && ok "$g: $n particiones asignadas" || mal "$g: $n particiones"; done
echo "5) RabbitMQ (flujo de categorias)"
q=$($S ubuntu@$C "docker exec rabbitmq rabbitmqctl list_queues -p mesatech name consumers --silent 2>/dev/null")
echo "$q" | grep -q "solicitudes.catalogo.queue.*1" && ok "cola solicitudes.catalogo.queue con 1 consumidor" || mal "cola sin consumidor: $q"
echo "6) RDS (cada servicio en su propia base)"
sql_sol "SELECT COUNT(*) AS solicitudes FROM solicitudes;" >/dev/null 2>&1 && ok "RDS Solicitudes responde" || mal "RDS Solicitudes"
sql_cat "SELECT COUNT(*) AS prioridades FROM prioridades;" >/dev/null 2>&1 && ok "RDS Catalogo responde" || mal "RDS Catalogo"
echo "7) API Gateway (sin token debe responder 401)"
c=$(curl -s -m 10 -o /dev/null -w '%{http_code}' $API/v1/solicitudes); [ "$c" = 401 ] && ok "GET /v1/solicitudes sin token: 401" || mal "HTTP $c"
echo; [ $FALLAS = 0 ] && echo "TODO LISTO" || echo "HAY FALLAS: revisar antes de presentar"

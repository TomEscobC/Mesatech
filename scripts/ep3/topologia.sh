#!/usr/bin/env bash
# EP3 · topologia verificada: particiones de cada topico y asignacion real de particiones a los miembros de cada grupo.
. "$(dirname "$0")/entorno.sh"
echo "===== [EP3] Topicos y particiones ====="; ahora
kafka_cli kafka-topics --bootstrap-server localhost:29092 --describe 2>/dev/null | grep -E "^Topic:" | sed -E 's/TopicId: [^[:space:]]+[[:space:]]+//' | grep -E "solicitudes|catalogo|mesatech"
echo; echo "===== [EP3] Asignacion de particiones por grupo (concurrencia 3 = un hilo por particion) ====="
for g in mesatech-solicitudes-creadas mesatech-solicitudes-estados mesatech-catalogo-prioridades; do
  echo; echo "grupo $g"
  kafka_cli kafka-consumer-groups --bootstrap-server localhost:29092 --describe --group $g --members --verbose 2>/dev/null | awk '$5 ~ /^[0-9]+$/ {printf "  %-12s #PART=%s ASIGNACION=%s\n",$4,$5,$6}' | sed -E 's/consumer-[a-z-]*-([0-9]+)/hilo-\1/'
done

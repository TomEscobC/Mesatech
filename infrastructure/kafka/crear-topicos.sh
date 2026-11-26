#!/usr/bin/env bash
# Crea los topicos de topicos.conf (3 particiones cada uno) dentro del contenedor kafka y los describe.
# Uso (en EC2-C, carpeta ~/kafka): ./crear-topicos.sh
cd "$(dirname "$0")"
BS=localhost:29092
while IFS=: read -r t p; do
  case "$t" in ''|\#*) continue;; esac
  docker exec kafka kafka-topics --bootstrap-server $BS --create --if-not-exists --topic "$t" --partitions "$p" --replication-factor 1
done < topicos.conf
echo "----- topicos"
docker exec kafka kafka-topics --bootstrap-server $BS --describe | grep -E "^Topic: (solicitudes|catalogo|mesatech)" 

#!/usr/bin/env bash
# EP3 · lote sesgado: toda la carga usa la misma key, asi que una sola particion acumula lag mientras las otras quedan en 0.
. "$(dirname "$0")/entorno.sh"; L="$(dirname "$0")/lag.sh"
N=${1:-45}; BASE=${2:-8000}
echo "################ LOTE SESGADO · N=$N · toda la carga con la misma key (concurrencia 3) ################"
DESDE=$($S ubuntu@$B "date -u '+%Y-%m-%d %H:%M:%S'"); echo "inicio $DESDE UTC"
echo "== ANTES"; bash $L describe | tail -4
bash $L lote $N $BASE sesgado; sleep 2
echo "== CON eventos pendientes (una sola particion acumula)"; bash $L describe
sleep 4; echo "== 4 s despues"; bash $L describe | tail -4
bash $L medir $N $BASE "$DESDE"
echo "== DESPUES"; bash $L describe | tail -4

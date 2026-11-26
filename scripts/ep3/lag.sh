#!/usr/bin/env bash
# EP3 · consumer lag e incidente operativo sobre solicitudes.estados (los otros dos topicos siguen operando).
# Subcomandos:
#   describe [grupo]                    lag por particion y total del grupo (CURRENT-OFFSET, LOG-END-OFFSET, LAG)
#   miembros [grupo]                    asignacion real de particiones a los miembros del grupo
#   config <concurrencia> <demora_ms>   reconfigura ms-solicitudes (EC2-B) y lo reinicia
#   lote <N> <base> [distribuido|sesgado]  publica N eventos de estado validos (solicitudId = base + i)
#   medir <N> <base> <desde_UTC>       sigue el lag hasta 0 y resume tiempo, tasa y filas en RDS
#   incidente <concurrencia> <N> <base> <demora_ms>   secuencia completa con las mediciones del informe
. "$(dirname "$0")/entorno.sh"
G_EST=mesatech-solicitudes-estados; T_EST=solicitudes.estados
CG="kafka-consumer-groups --bootstrap-server localhost:29092"

describe(){ local g=${1:-$G_EST}; echo "[$(ahora)] grupo=$g"
  kafka_cli $CG --describe --group $g 2>/dev/null | awk '$3 ~ /^[0-9]+$/ {cur=($4=="-")?0:$4; lag=$5-cur; printf "%-30s %-20s part=%s CURRENT-OFFSET=%-6s LOG-END-OFFSET=%-6s LAG=%-5s\n",$1,$2,$3,$4,$5,lag; t+=lag} END{print "LAG TOTAL del grupo en el topico: " t+0}'; }
miembros(){ local g=${1:-$G_EST}; echo "[$(ahora)] miembros del grupo $g"; kafka_cli $CG --describe --group $g --members --verbose 2>/dev/null | awk 'NR>1 && NF>3' | cut -c1-200; }

config(){ local conc=$1 demora=$2
  echo "[$(ahora)] ms-solicitudes: concurrencia=$conc demora_simulada_estados=${demora}ms"
  $S ubuntu@$B "sudo sed -i '/^KAFKA_CONCURRENCY=/d;/^KAFKA_DELAY_ESTADOS_MS=/d' /etc/mesatech/solicitudes.env; printf 'KAFKA_CONCURRENCY=$conc\nKAFKA_DELAY_ESTADOS_MS=$demora\n' | sudo tee -a /etc/mesatech/solicitudes.env >/dev/null; sudo systemctl restart mesatech-solicitudes"
  for i in $(seq 1 30); do sleep 3; n=$(kafka_cli $CG --describe --group $G_EST --members 2>/dev/null | awk '$5 ~ /^[0-9]+$/ {s+=$5} END{print s+0}'); [ "$n" = "3" ] && break; done
  echo "particiones asignadas al grupo: $n de 3"; }

lote(){ local N=$1 base=$2 modo=${3:-distribuido}
  python3 - "$N" "$base" "$modo" <<'PY' | $S ubuntu@$C "docker exec -i kafka kafka-console-producer --bootstrap-server localhost:29092 --topic $T_EST --property parse.key=true --property 'key.separator=|'" 2>&1 | grep -v '^$'
import sys,json,uuid,datetime
n,base,modo=int(sys.argv[1]),int(sys.argv[2]),sys.argv[3]
now=datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
for i in range(1,n+1):
    sid=base+i
    key=str(sid) if modo=="distribuido" else "7777"      # sesgado: toda la carga con la misma key => una sola particion
    ev={"eventId":str(uuid.uuid4()),"tipoEvento":"SOLICITUD_ESTADO_CAMBIADO","solicitudId":sid,"estadoAnterior":"ASIGNADA","estadoNuevo":"EN_PROCESO","fechaOperacion":now}
    print(key+"|"+json.dumps(ev,separators=(",",":")))
PY
  echo "lote publicado: N=$N base=$base modo=$modo"; }

medir(){ local N=$1 base=$2 desde=$3
  echo "[$(ahora)] siguiendo el lag hasta recuperar (se consulta cada ~1 s dentro de la EC2-C)"
  $S ubuntu@$C "t0=\$(date +%s.%N); while :; do o=\$(docker exec kafka $CG --describe --group $G_EST 2>/dev/null | awk '\$3 ~ /^[0-9]+\$/ {c=(\$4==\"-\")?0:\$4; l=\$5-c; printf \"p%s=%s \",\$3,l; t+=l} END{print \"TOTAL=\" t+0}'); echo \"\$(date -u +%H:%M:%S) \$o\"; case \"\$o\" in *TOTAL=0) break;; esac; [ \$(echo \"\$(date +%s.%N) - \$t0 > 300\" | bc) = 1 ] && break; sleep 1; done; echo \"segundos_desde_el_inicio_de_la_medicion=\$(echo \"\$(date +%s.%N) - \$t0\" | bc | cut -c1-6)\""
  echo "-- RDS Solicitudes: filas del lote y ventana real de procesamiento"
  sql_sol "SELECT COUNT(*) AS filas, MIN(fecha_proceso) AS primera, MAX(fecha_proceso) AS ultima, ROUND(TIMESTAMPDIFF(MICROSECOND,MIN(fecha_proceso),MAX(fecha_proceso))/1000000,1) AS ventana_s, ROUND(COUNT(*)/GREATEST(TIMESTAMPDIFF(MICROSECOND,MIN(fecha_proceso),MAX(fecha_proceso))/1000000,0.001),1) AS msg_por_s FROM seguimiento_estado WHERE solicitud_id BETWEEN $((base+1)) AND $((base+N)) AND fecha_proceso >= '$desde';"
  echo "-- filas por particion de origen"
  sql_sol "SELECT kafka_particion AS part, COUNT(*) AS filas FROM seguimiento_estado WHERE solicitud_id BETWEEN $((base+1)) AND $((base+N)) AND fecha_proceso >= '$desde' GROUP BY kafka_particion ORDER BY 1;"; }

incidente(){ local conc=$1 N=$2 base=$3 demora=$4
  echo "################ INCIDENTE DE LAG · concurrencia=$conc · N=$N · demora=${demora}ms · base=$base ################"
  config $conc $demora; miembros
  echo; echo "== 1) ANTES de la acumulacion"; describe
  DESDE=$($S ubuntu@$B "date -u '+%Y-%m-%d %H:%M:%S'")
  echo; echo "== 2) Aumento de demanda: se publica el lote ($N eventos) · inicio $DESDE UTC"; lote $N $base distribuido
  echo; echo "== 3) CON eventos pendientes (el resto de los topicos sigue operando: se crea una solicitud en solicitudes.creadas)"
  sleep 2; describe
  R=$($S ubuntu@$A "curl -s -X POST http://$PB:8081/v1/solicitudes -H 'Content-Type: application/json' -d '{\"titulo\":\"EP3-durante-incidente\",\"descripcion\":\"otro topico operando\",\"categoria\":\"Hardware\",\"prioridad\":\"Alta\",\"usuarioSolicitante\":\"prueba.ep3@test.cl\"}'")
  ID=$(echo "$R" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])'); sleep 4
  echo "solicitud $ID creada durante el incidente; su resultado en solicitudes.creadas:"; log_de B "\"key\":\"$ID\"" | fmt_log | grep creadas
  echo; echo "== 4) Recuperacion"; medir $N $base "$DESDE"
  echo; echo "== 5) DESPUES de la recuperacion"; describe; }

case "${1:-}" in
describe) describe "${2:-}";; miembros) miembros "${2:-}";; config) config "$2" "$3";;
lote) lote "$2" "$3" "${4:-distribuido}";; medir) medir "$2" "$3" "$4";; incidente) incidente "$2" "$3" "$4" "$5";;
*) sed -n 2,11p "$0";; esac

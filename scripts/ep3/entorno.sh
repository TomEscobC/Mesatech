#!/usr/bin/env bash
# Variables y funciones comunes de los scripts EP3. Se carga con:  . "$(dirname "$0")/entorno.sh"
# Las IP PUBLICAS de B y C cambian cada vez que se reinicia el laboratorio: actualizarlas aqui (o exportarlas antes).
A=${A:-3.224.36.53}; B=${B:-3.83.244.80}; C=${C:-34.207.183.200}
PA=172.31.17.19; PB=172.31.27.102; PC=172.31.20.248            # IP privadas (no cambian)
KEY=${KEY:-$HOME/Descargas/labsuser_ep3.pem}
CAT=mesatech-rds-catalogo.cfhzbmtfp0on.us-east-1.rds.amazonaws.com
SOL=mesatech-rds-solicitudes.cfhzbmtfp0on.us-east-1.rds.amazonaws.com
API=${API:-https://3xcpu0mmcj.execute-api.us-east-1.amazonaws.com}
set -a; . ~/.mesatech_secrets; set +a                           # DB_CAT_APP, DB_SOL_APP (fuera del repositorio)
S="ssh -i $KEY -o StrictHostKeyChecking=accept-new -o LogLevel=ERROR"
LOGREM=/opt/mesatech/logs/operacion.jsonl

# sql_sol "SELECT ..."  /  sql_cat "SELECT ..."  (desde la EC2 propietaria; la clave viaja por stdin)
sql_sol(){ { echo "$DB_SOL_APP"; echo "$1"; } | $S ubuntu@$B "read -r P; MYSQL_PWD=\$P mysql -h $SOL -u solicitudes_app mesatech_solicitudes_db --table 2>&1 | grep -v 'Using a password'"; }
sql_cat(){ { echo "$DB_CAT_APP"; echo "$1"; } | $S ubuntu@$A "read -r P; MYSQL_PWD=\$P mysql -h $CAT -u catalogo_app mesatech_catalogo_db --table 2>&1 | grep -v 'Using a password'"; }

# kafka_cli <comando dentro del contenedor kafka>
kafka_cli(){ $S ubuntu@$C "docker exec -i kafka $*"; }

# fmt_log: formatea lineas JSON de operacion.jsonl (stdin) en columnas legibles
fmt_log(){ python3 -c '
import sys,json
for l in sys.stdin:
    l=l.strip()
    if not l.startswith("{"): continue
    d=json.loads(l)
    print("%s %-5s %-11s %-32s %-21s p=%-2s off=%-4s key=%-4s ev=%s %s%s" % (d["fecha_utc"][11:23], d["nivel"], d.get("servicio","")[9:], d.get("grupo","-"), d.get("topico",""), d.get("particion","-"), d.get("offset","-"), d.get("key","-"), (d.get("eventId") or "-")[:8], d["resultado"], (" campo="+d["campo"]+" motivo="+d["motivo"]) if d.get("campo") else ""))
'; }
# log_de <A|B> [filtro grep]: lee el log operativo del servicio de esa EC2
log_de(){ local h=$A; [ "$1" = B ] && h=$B; $S ubuntu@$h "cat $LOGREM 2>/dev/null" | { if [ -n "${2:-}" ]; then grep -E "$2"; else cat; fi; }; }
ahora(){ date -u +"%Y-%m-%d %H:%M:%S UTC"; }

#!/usr/bin/env bash
# EP3 · exporta el log operativo de ambos servicios (EC2-A y EC2-B) en un unico operacion.jsonl ordenado por fecha UTC.
# Uso: bash scripts/ep3/exportar-log.sh [salida]   (por defecto docs/ep3/operacion.jsonl)
. "$(dirname "$0")/entorno.sh"
OUT=${1:-$(dirname "$0")/../../docs/ep3/operacion.jsonl}
{ log_de A; log_de B; } | grep '^{' | python3 -c '
import sys,json
rows=[json.loads(l) for l in sys.stdin if l.strip()]
rows.sort(key=lambda d:d["fecha_utc"])
for d in rows: print(json.dumps(d,ensure_ascii=False,separators=(",",":")))
' > "$OUT"
echo "exportado: $OUT ($(wc -l < "$OUT") registros)"
python3 - "$OUT" <<'PY'
import sys,json,collections
c=collections.Counter(); srv=collections.Counter()
for l in open(sys.argv[1]):
    d=json.loads(l); c[d["resultado"]]+=1; srv[d["servicio"]]+=1
print("por servicio:",dict(srv)); print("por resultado:"); [print("  %-34s %d"%(k,v)) for k,v in sorted(c.items())]
PY

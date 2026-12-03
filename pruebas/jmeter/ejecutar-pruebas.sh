#!/usr/bin/env bash
# Pruebas de la API de Rupi con Apache JMeter (funcionales CP-01 a CP-23 y carga).
# Requiere la API de Spring Boot corriendo (por defecto http://localhost:8081) y Apache JMeter 5.6.3.
#
#   bash pruebas/jmeter/ejecutar-pruebas.sh
#   USUARIOS=5 VUELTAS=50 MAX_MS=1500 bash pruebas/jmeter/ejecutar-pruebas.sh
#   JMETER=/opt/apache-jmeter-5.6.3/bin/jmeter bash pruebas/jmeter/ejecutar-pruebas.sh
set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
API_HOST="${API_HOST:-localhost}"
PUERTO="${PUERTO:-8081}"
ORIGEN="${ORIGEN:-http://localhost:5173}"
USUARIO="${USUARIO:-estudiante.demo}"
CLAVE="${CLAVE:-123456}"
USUARIOS="${USUARIOS:-5}"
RAMPA="${RAMPA:-5}"
VUELTAS="${VUELTAS:-20}"
MAX_MS="${MAX_MS:-2000}"

buscar_jmeter() {
  if [[ -n "${JMETER:-}" ]]; then echo "$JMETER"; return; fi
  if [[ -n "${JMETER_HOME:-}" && -x "$JMETER_HOME/bin/jmeter" ]]; then echo "$JMETER_HOME/bin/jmeter"; return; fi
  if command -v jmeter >/dev/null 2>&1; then command -v jmeter; return; fi
  if [[ -x "$HOME/apache-jmeter-5.6.3/bin/jmeter" ]]; then echo "$HOME/apache-jmeter-5.6.3/bin/jmeter"; return; fi
  echo "No se encontró JMeter. Instala Apache JMeter 5.6.3 y define JMETER_HOME o JMETER." >&2
  exit 2
}

cuentas=$(( $(grep -cve '^\s*$' "$DIR/usuarios.csv") - 1 ))
if (( USUARIOS > cuentas )); then
  echo "Hay $cuentas cuentas en usuarios.csv y pediste $USUARIOS usuarios virtuales." >&2
  echo "Rupi permite una sola sesión por cuenta: agrega cuentas al CSV o baja USUARIOS." >&2
  exit 2
fi

if ! curl -s -o /dev/null --max-time 5 "http://$API_HOST:$PUERTO/api/v1/auth/options"; then
  echo "La API no responde en http://$API_HOST:$PUERTO. Inicia Rupi antes de las pruebas." >&2
  exit 2
fi

JMETER_BIN="$(buscar_jmeter)"
OUT="$DIR/resultados/$(date +%Y%m%d-%H%M%S)"
mkdir -p "$OUT"
echo "JMeter: $JMETER_BIN"
echo "Resultados: $OUT"

"$JMETER_BIN" -n -t "$DIR/rupi-api.jmx" -l "$OUT/resultados.jtl" -j "$OUT/jmeter.log" -e -o "$OUT/reporte-html" \
  -Jhost="$API_HOST" -Jport="$PUERTO" -Jorigin="$ORIGEN" -Jusuario="$USUARIO" -Jclave="$CLAVE" \
  -Jusuarios="$USUARIOS" -Jrampa="$RAMPA" -Jvueltas="$VUELTAS" -Jmaxms="$MAX_MS"

estado=0
python3 - "$OUT/resultados.jtl" <<'EOF' || estado=$?
import collections, csv, math, sys

filas = list(csv.DictReader(open(sys.argv[1], encoding="utf-8")))
funcionales = [f for f in filas if f["label"].startswith("CP-")]
carga = collections.defaultdict(list)
for f in filas:
    if f["label"].startswith("CARGA"):
        carga[f["label"]].append(f)

print("\n=== Pruebas funcionales ===")
for f in funcionales:
    if f["success"] == "true":
        print(f" [PASS] {f['label']}")
    else:
        print(f" [FAIL] {f['label']} - HTTP {f['responseCode']}: {f['failureMessage']}")

print("\n=== Prueba de carga ===")
fallos_carga = 0
for etiqueta, grupo in carga.items():
    tiempos = sorted(int(f["elapsed"]) for f in grupo)
    errores = sum(f["success"] != "true" for f in grupo)
    fallos_carga += errores
    p90 = tiempos[max(0, math.ceil(len(tiempos) * 0.9) - 1)]
    print(f" {etiqueta:<30} peticiones={len(tiempos):4} errores={errores} "
          f"promedio={sum(tiempos) / len(tiempos):.0f} ms p90={p90} ms max={tiempos[-1]} ms")

fallos = sum(f["success"] != "true" for f in funcionales)
total_carga = sum(len(g) for g in carga.values())
print(f"\nFuncionales: {len(funcionales) - fallos} de {len(funcionales)} aprobadas. "
      f"Carga: {total_carga} peticiones, {fallos_carga} con error.")
sys.exit(1 if fallos or fallos_carga else 0)
EOF
echo "Reporte HTML: $OUT/reporte-html/index.html"
exit $estado

#!/usr/bin/env bash
# Arranca Rupi en Linux: MySQL 8.4 portable (3307), API Spring Boot (8081), API Django (8082), IA del tutor (8000) y web Vite (5173).
# Equivalente a Iniciar-Rupi.ps1. Uso: ./iniciar-rupi.sh [--recompilar]
set -euo pipefail
cd "$(dirname "$(readlink -f "$0")")"
ROOT="$PWD"; L="$ROOT/.local"
[ -f "$L/env.sh" ] || { echo "Falta .local/env.sh: prepara MySQL y credenciales (ver LEEME-LOCAL.md)." >&2; exit 1; }
# shellcheck disable=SC1091
. "$L/env.sh"
export PATH="$JAVA_HOME/bin:$PATH"
MYSQL_HOME=$(ls -d "$L"/mysql-8.4*-linux-* | head -n1)
# HU-45: la API y la consola comparten el token del monitor; se guarda en .local para que sigan coincidiendo
# aunque solo se reinicie una de las dos.
if [ -z "${RUPI_MONITOR_TOKEN:-}" ]; then
  [ -s "$L/monitor.token" ] || (umask 077; head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' >"$L/monitor.token")
  RUPI_MONITOR_TOKEN=$(cat "$L/monitor.token")
fi
export RUPI_MONITOR_TOKEN
mkdir -p "$L/sockets"

puerto_abierto() { (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null; }
esperar() {
  for _ in $(seq 60); do puerto_abierto "$1" && return 0; sleep 1; done
  echo "No inició el puerto $1. Revisa los logs en .local." >&2; exit 1
}

if ! puerto_abierto 3307; then
  nohup "$MYSQL_HOME/bin/mysqld" --defaults-file="$L/my.cnf" >/dev/null 2>&1 &
fi
esperar 3307

JAR="$ROOT/backend/api-spring-boot/target/rupi-api-0.1.0-SNAPSHOT.jar"
if [ "${1:-}" = "--recompilar" ] || [ ! -f "$JAR" ]; then
  mvn -f "$ROOT/backend/api-spring-boot/pom.xml" -B package
fi

if ! puerto_abierto 8081; then
  nohup java "-Djdk.net.unixdomain.tmpdir=$L/sockets" -Djava.net.preferIPv4Stack=true -jar "$JAR" \
    >"$L/api.log" 2>"$L/api-error.log" &
  echo $! >"$L/api.pid"
fi
esperar 8081

# API administrativa Django (HU-41 a HU-45). Requiere backend/admin-django/.venv (ver su README).
ADMIN_PY="$ROOT/backend/admin-django/.venv/bin/python"
if ! puerto_abierto 8082; then
  if [ -x "$ADMIN_PY" ]; then
    # cd va aparte: con «cd && cmd &» el pid guardado sería el del subshell y detener-rupi.sh no hallaría Django.
    (cd "$ROOT/backend/admin-django" || exit 1
     RUPI_ADMIN_DB_PORT="${RUPI_ADMIN_DB_PORT:-3307}" nohup "$ADMIN_PY" manage.py runserver 127.0.0.1:8082 --noreload \
       >"$L/admin.log" 2>"$L/admin-error.log" &
     echo $! >"$L/admin.pid")
    esperar 8082
  else
    echo "Sin entorno de Django: la consola /admin no estará disponible (ver backend/admin-django/README.md)." >&2
  fi
fi

# Servicio de IA del Tutor Rupi (FastAPI, 8000), como en Iniciar-Rupi.ps1. Usa GEMINI_API_KEY de env.sh y el
# token del monitor para la moderación de Django. Requiere backend/service-ia/.venv (ver su README).
IA_PY="$ROOT/backend/service-ia/.venv/bin/python"
if ! puerto_abierto 8000; then
  if [ -x "$IA_PY" ]; then
    (cd "$ROOT/backend/service-ia" || exit 1
     nohup "$IA_PY" -m uvicorn main:app --host 127.0.0.1 --port 8000 \
       >"$L/ia.log" 2>"$L/ia-error.log" &
     echo $! >"$L/ia.pid")
    esperar 8000
  else
    echo "Sin entorno de Python para la IA: el Tutor IA no responderá (ver backend/service-ia/README.md)." >&2
  fi
fi

if ! puerto_abierto 5173; then
  (cd "$ROOT/frontend/web-react" && nohup node "$ROOT/node_modules/vite/bin/vite.js" --host 127.0.0.1 --port 5173 --strictPort \
    >"$L/web.log" 2>"$L/web-error.log" & echo $! >"$L/web.pid")
fi
esperar 5173
echo "Rupi disponible en http://localhost:5173"

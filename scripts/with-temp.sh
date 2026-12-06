#!/usr/bin/env bash
# Ejecuta un comando con un directorio temporal privado que se limpia al salir.
set -euo pipefail
if (( $# == 0 )); then
  echo "Uso: $0 comando [argumentos...]" >&2
  exit 2
fi
recipe_task_tmp="$(mktemp -d /tmp/recipe-app.XXXXXXXX)"
cleanup() {
  # Solo la ruta creada por esta ejecución; nunca buscar o borrar por patrones.
  rm -rf -- "$recipe_task_tmp"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
export TMPDIR="$recipe_task_tmp"
export TMP="$recipe_task_tmp"
export TEMP="$recipe_task_tmp"
"$@"

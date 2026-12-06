#!/usr/bin/env bash
set -euo pipefail
repo_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
compose_file="$repo_root/local/docker-compose.yml"
# Evita elegir el ejecutable de Docker Desktop heredado en PATH desde Windows.
export PODMAN_COMPOSE_PROVIDER="${PODMAN_COMPOSE_PROVIDER:-$(command -v podman-compose || true)}"
case "${1:-}" in
  up) podman compose -f "$compose_file" up -d ;;
  down) podman compose -f "$compose_file" down ;;
  status) podman compose -f "$compose_file" ps ;;
  check)
    AWS_ACCESS_KEY_ID=local AWS_SECRET_ACCESS_KEY=local \
      aws dynamodb list-tables --endpoint-url http://127.0.0.1:8000 \
      --region eu-south-2 --no-cli-pager
    ;;
  *) echo "Uso: $0 {up|down|status|check}" >&2; exit 2 ;;
esac

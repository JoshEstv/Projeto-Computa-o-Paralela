#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE=(docker compose -f "$ROOT/mpi/docker-compose.yml")
SIZE="${1:-16777216}"
REPETITIONS="${2:-35}"
WARMUP="${3:-5}"
OUTPUT="${4:-$ROOT/results/mpi_benchmarks.csv}"

mkdir -p "$(dirname "$OUTPUT")"

"${COMPOSE[@]}" build node1
"${COMPOSE[@]}" up -d --no-build --force-recreate

cleanup() {
    "${COMPOSE[@]}" down -v >/dev/null 2>&1 || true
}
trap cleanup EXIT

ready=0
for _ in $(seq 1 50); do
    if "${COMPOSE[@]}" exec -T node1 ssh -o ConnectTimeout=1 -o BatchMode=yes node2 true >/dev/null 2>&1 \
        && "${COMPOSE[@]}" exec -T node1 ssh -o ConnectTimeout=1 -o BatchMode=yes node3 true >/dev/null 2>&1; then
        ready=1
        break
    fi
    sleep 0.2
done
if [ "$ready" -ne 1 ]; then
    echo "MPI nodes did not become reachable over SSH" >&2
    exit 1
fi

printf 'variant,configuration,size,repetition,time_ms,result\n' > "$OUTPUT"

for ranks in 3 6 12; do
    per_node=$((ranks / 3))
    "${COMPOSE[@]}" exec -T node1 mpirun \
        --allow-run-as-root \
        --oversubscribe \
        --host "node1:${per_node},node2:${per_node},node3:${per_node}" \
        --map-by "ppr:${per_node}:node" \
        --bind-to none \
        /usr/local/bin/mpi_dot "$SIZE" "$REPETITIONS" "$WARMUP" 3 >> "$OUTPUT"
done

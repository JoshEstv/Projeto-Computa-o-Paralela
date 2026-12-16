#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

./mvnw -q -pl dotproduct -am compile -DskipTests
./mvnw -q -pl dotproduct exec:exec@benchmark
./mvnw -q -pl dotproduct exec:exec@locality
bash scripts/run-mpi.sh 16777216 35 5 results/mpi_benchmarks.csv

CP_FILE="$(mktemp)"
trap 'rm -f "$CP_FILE"' EXIT
./mvnw -q -pl dotproduct dependency:build-classpath -Dmdep.outputFile="$CP_FILE" >/dev/null
CP="dotproduct/target/classes:$(cat "$CP_FILE")"
java -cp "$CP" joshuan.dotproduct.benchmark.Summarize results/java_benchmarks.csv > results/java_summary.csv
java -cp "$CP" joshuan.dotproduct.benchmark.Summarize results/locality_benchmarks.csv > results/locality_summary.csv
java -cp "$CP" joshuan.dotproduct.benchmark.Summarize results/mpi_benchmarks.csv > results/mpi_summary.csv

python3 scripts/generate_plots.py
echo "Concluido: resultados em results/, figuras em report/figures/"

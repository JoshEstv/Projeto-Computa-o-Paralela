# Joshuan, Evelyn e Ewerson - Produto Interno (2a unidade)

Implementacoes do produto interno (dot product) com foco em localidade de cache,
OpenMP e MPI, conforme o roteiro da disciplina.

## Modulos

- `cache-probe`: processador de anotacoes que le a topologia de cache do Linux em
  tempo de compilacao e gera `CacheProfile`.
- `dotproduct`: kernels `SequentialDotProduct`, `CacheAwareDotProduct` e
  `OpenMpDotProduct` (JNI + `src/main/native/openmp_dot.c`), alem dos benchmarks e da
  analise estatistica (`Statistics`, `Summarize`).
- `mpi`: implementacao MPI (`mpi_dot.c`), `Dockerfile` e `docker-compose.yml` com 3
  hospedeiros.
- `scripts`: `run-mpi.sh` e `generate_plots.py`.
- `results`: CSVs brutos e resumos com IC 95%.
- `report`: relatorio (`RELATORIO.md`) e figuras (`figures/`).

## Comandos

Para rodar tudo de uma vez (compilacao, benchmarks, MPI, resumos e figuras):

```bash
bash scripts/run-all.sh
```

Ou passo a passo:

```bash
./mvnw -pl dotproduct -am compile -DskipTests
./mvnw -pl dotproduct exec:exec@benchmark
./mvnw -pl dotproduct exec:exec@locality
bash scripts/run-mpi.sh 16777216 35 5 results/mpi_benchmarks.csv
python3 scripts/generate_plots.py
```

Ver `report/RELATORIO.md` para a analise completa e comandos de sumarizacao.

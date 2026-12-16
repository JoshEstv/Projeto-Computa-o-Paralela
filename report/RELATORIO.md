# Relatorio - Produto Interno: Cache-aware, OpenMP e MPI

Trabalho da 2a unidade de Computacao Paralela e Distribuida.

## 1. Ambiente experimental

- CPU: Intel Core i5-1235U (12 threads logicas, arquitetura hibrida com nucleos P e E).
- Cache L1d: 49.152 bytes por nucleo; L2: 1.310.720 bytes; L3: 12.582.912 bytes.
- Sistema operacional: Linux; compilador C: GCC com `-O3 -march=native -fopenmp`.
- JVM: OpenJDK 21.
- Vetor principal: 16.777.216 elementos `double` (128 MiB por vetor, 256 MiB no total).
- Repeticoes: 35 por configuracao, apos 5 execucoes de aquecimento (20 no experimento de localidade).
- Estatistica: media, desvio padrao amostral e intervalo de confianca de 95% usando a distribuicao t de Student com 34 graus de liberdade (`Statistics.java`).

Os dados brutos estao em `results/*_benchmarks.csv` e os resumos estatisticos em
`results/*_summary.csv`. As figuras estao em `report/figures/`.

## 2. Variacao cache-aware (descoberta em tempo de compilacao)

`cache-probe` define o processador de anotacoes `CacheProfileProcessor`, acionado por
`@GenerateCacheProfile`. Durante a compilacao ele le a topologia de cache exposta pelo
Linux em `/sys/devices/system/cpu/.../cache/index*/` e gera a classe
`joshuan.dotproduct.generated.CacheProfile` com constantes `CACHE_LINE_BYTES`,
`L1D_BYTES`, `L2_BYTES` e `L3_BYTES`. Na maquina usada foram descobertos:

| Constante | Valor |
|---|---:|
| `CACHE_LINE_BYTES` | 64 B |
| `L1D_BYTES` | 49.152 B |
| `L2_BYTES` | 1.310.720 B |
| `L3_BYTES` | 12.582.912 B |

`CacheAwareDotProduct` divide os vetores em blocos cujo tamanho e calculado em tempo de
compilacao: metade da L1d comporta os dois tiles de entrada; o resultado e alinhado ao
multiplo de `UNROLL * LINE_ELEMENTS` (4 * 8 = 32 elementos). Com L1d = 49.152 B, o bloco
tem 1.536 elementos (12 KiB por vetor). Cada bloco e processado com desenrolamento
manual de 4 acumuladores, reduzindo dependencias na cadeia de soma; o acumulador final
e somado ao total ao fim de cada bloco. Assim, o working set de cada bloco cabe na L1d e
o padrao de acesso permanece sequencial, melhorando a localidade espacial e temporal.

A figura abaixo compara tempo medio por tamanho de vetor (35 repeticoes, IC 95%):

![Localidade](figures/fig_localidade.png)

| Tamanho | Sequencial (ms) | IC 95% (ms) | Cache-aware (ms) | IC 95% (ms) | Speedup |
|---:|---:|---:|---:|---:|---:|
| 16.384 | 0,0671 | +/-0,0073 | 0,0282 | +/-0,0041 | 2,38 |
| 65.536 | 0,0496 | +/-0,0010 | 0,0687 | +/-0,0153 | 0,72 |
| 262.144 | 0,2294 | +/-0,0439 | 0,1728 | +/-0,0233 | 1,33 |
| 1.048.576 | 1,1755 | +/-0,1613 | 1,7889 | +/-0,2275 | 0,66 |
| 4.194.304 | 8,6490 | +/-1,4487 | 4,7471 | +/-0,3677 | 1,82 |
| 16.777.216 | 19,8414 | +/-1,0605 | 25,8299 | +/-3,2087 | 0,77 |

O ganho e oscilante: ha vantagem clara em 16K e 4M, mas em 64K, 1M e 16M o kernel
cache-aware ficou mais lento. Parte disso decorre de ruido da maquina (frequencia
variavel, nucleos P/E concorrendo com o sistema) e da propria JIT, que vetoriza o laco
sequencial simples de forma agressiva mas tem mais dificuldade com o laco em blocos e o
desenrolamento manual. Em 16M, ambos os vetores ocupam 256 MiB, muito acima da L3, e o
bloco de 1.536 elementos nao evita o streaming a partir da RAM; o overhead de controle
dos blocos e das reducoes parciais se paga apenas em alguns tamanhos. O experimento de
localidade sugere que o beneficio depende fortemente do patamar de cache em que os
vetores se encaixam, e nao ha ganho uniforme.

## 3. Variacao OpenMP

`OpenMpDotProduct` chama uma biblioteca nativa (`libopenmp_dot.so`, compilada pelo Maven
com `-fopenmp`) via JNI. A funcao C:

```c
#pragma omp parallel for reduction(+:sum) schedule(static)
for (jsize i = 0; i < length; i++) {
    sum += pa[i] * pb[i];
}
```

Justificativa das diretivas:

- `parallel for`: divide as iteracoes independentes do laco entre threads.
- `reduction(+:sum)`: evita condicao de corrida na acumulacao; cada thread mantem soma
  parcial e o runtime combina os valores no fim, preservando a Associatividade (com o
  erro de ponto flutuante esperado).
- `schedule(static)`: iteraoes tem custo uniforme (um produto e uma soma por elemento),
  entao a distribuicao estatica em fatias contiguas e barata e oferece boa localidade
  espacial, sem overhead de agendamento dinamico.
- `omp_set_dynamic(0)` e `omp_set_num_threads(threads)`: fixam o numero de threads para
  que o experimento controle a variavel independente.
- `GetPrimitiveArrayCritical`/`ReleasePrimitiveArrayCritical`: fixam o array JNI evitando
  copia para memoria nativa, pagando apenas o custo de regiao critica curta.

Resultados com 16M elementos:

![OpenMP](figures/fig_openmp.png)

| Threads | Media (ms) | IC 95% (ms) | Speedup vs sequencial |
|---:|---:|---:|---:|
| 1 | 19,6117 | +/-0,4392 | 1,05 |
| 2 | 18,2451 | +/-0,6722 | 1,12 |
| 4 | 20,1383 | +/-1,6980 | 1,02 |
| 8 | 26,0698 | +/-1,5140 | 0,79 |
| 12 | 24,3437 | +/-1,1082 | 0,84 |

O melhor resultado ocorreu com 2 threads (18,25 ms), apenas ~12% mais rapido que o
sequencial. Acima disso o tempo piora: a tarefa e limitada por largura de banda de
memoria (cada iteracao le 16 B e faz uma multiplicacao e uma soma), e o i5-1235U e
hibrido: a partir de 4 threads o escalonador pode colocar threads em nucleos E mais
lentos, e o custo de sincronizacao/reducao e da contencao no barramento de memoria
cresce. A 12 threads, todas as threads disputam os mesmos canais de memoria e o
overhead supera o ganho.

## 4. Variacao MPI

`mpi/mpi_dot.c` usa decomposicao por blocos contiguos: cada rank calcula seu intervalo
`[start, start + count)` (base mais resto para os primeiros ranks) e gera os vetores
localmente, sem comunicacao de dados de entrada. O calculo local usa 4 acumuladores
como o kernel cache-aware. Na regiao cronometrada:

1. `MPI_Barrier(MPI_COMM_WORLD)` sincroniza o inicio;
2. `MPI_Wtime()` mede o tempo;
3. `local_dot` calcula a soma parcial;
4. `MPI_Reduce(..., MPI_SUM, 0, MPI_COMM_WORLD)` reduz as parciais no rank 0;
5. `MPI_Wtime()` fecha a medicao; apenas o rank 0 imprime a linha CSV.

`scripts/run-mpi.sh` sobe tres containers Docker (`node1`, `node2`, `node3`) com OpenMPI e
SSH sem senha, e executa `mpirun` com `--host node1:n,node2:n,node3:n`,
`--map-by ppr:<n>:node`, `--bind-to none` e `--oversubscribe` para 3, 6 e 12 ranks
(1, 2 e 4 por hospedeiro). Os containers compartilham o mesmo kernel e a mesma CPU
fisica, portanto o experimento mede o overhead de MPI e a contencao entre processos
logicos, nao o speedup de maquinas fisicamente distintas.

Resultados com 16M elementos:

![MPI](figures/fig_mpi.png)

| Configuracao | Media (ms) | IC 95% (ms) |
|---|---:|---:|
| 3 ranks em 3 nos | 20,5516 | +/-1,0107 |
| 6 ranks em 3 nos | 23,0715 | +/-1,9387 |
| 12 ranks em 3 nos | 24,3417 | +/-1,4769 |

O melhor caso foi 3 ranks (20,55 ms), praticamente empatado com o sequencial (~20,5 ms)
e com o OpenMP de 2 threads. Mais ranks pioraram o tempo: as mensagens sao pequenas na
reducao, mas a barreira, o custo de inicializacao/sincronizacao do `MPI_Reduce` e a
disputa pela mesma memoria fisica somam-se ao trabalho de cada rank. Como cada
hospedeiro e um container na mesma maquina, nao ha ganho real de banda agregada.

## 5. Comparacao geral e conclusao

![Comparacao](figures/fig_comparacao.png)

| Variacao | Media (ms) | IC 95% (ms) | Speedup vs sequencial |
|---|---:|---:|---:|
| Sequencial | 20,5007 | +/-0,8646 | 1,00 |
| Cache-aware | 20,9439 | +/-0,8816 | 0,98 |
| OpenMP (melhor: 2 threads) | 18,2451 | +/-0,6722 | 1,12 |
| MPI (melhor: 3 ranks) | 20,5516 | +/-1,0107 | 1,00 |

Os intervalos de confianca de 95% se sobrepoem amplamente entre sequencial, cache-aware
e MPI, indicando que as diferencas observadas sao pequenas frente a variabilidade da
maquina; apenas OpenMP com 2 threads se separa ligeiramente. O produto interno e uma
operacao com intensidade aritmetica baixa (1 multiplicacao e 1 soma por 16 bytes lidos),
fortemente limitada por memoria. Por isso tecnicas de paralelismo com muitas threads ou
processos trazem overhead sem compensar a falta de banda, enquanto o ganho de
localidade depende de o bloco caber no nivel de cache certo e de a JIT/compilador nao
reescrever o laco de forma inesperada.

## 6. Reprodutibilidade

```bash
./mvnw -pl dotproduct -am compile -DskipTests
./mvnw -pl dotproduct exec:exec@benchmark
./mvnw -pl dotproduct exec:exec@locality
bash scripts/run-mpi.sh 16777216 35 5 results/mpi_benchmarks.csv
# resumos
CP="dotproduct/target/classes:$(./mvnw -q -pl dotproduct dependency:build-classpath -Dmdep.outputFile=/dev/stdout | tail -1)"
java -cp "$CP" joshuan.dotproduct.benchmark.Summarize results/java_benchmarks.csv > results/java_summary.csv
java -cp "$CP" joshuan.dotproduct.benchmark.Summarize results/locality_benchmarks.csv > results/locality_summary.csv
java -cp "$CP" joshuan.dotproduct.benchmark.Summarize results/mpi_benchmarks.csv > results/mpi_summary.csv
python3 scripts/generate_plots.py
```

## 7. Uso de IAG

Foi utilizado o assistente de codigo Claude Code para geracao e revisao do codigo
(Java, C/OpenMP, MPI, Docker e scripts), correcao da configuracao do Maven, automacao
da execucao dos benchmarks, calculo dos intervalos de confianca e geracao das figuras.
A metodologia incluiu leitura do roteiro da disciplina, implementacao incremental com
testes unitarios JUnit, execucao de 35 repeticoes por configuracao e analise estatistica
com t de Student. Os resultados foram obtidos por execucao real neste ambiente e os
numeros apresentados sao os medidos.

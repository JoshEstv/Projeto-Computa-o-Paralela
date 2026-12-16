#include <mpi.h>
#include <stdio.h>
#include <stdlib.h>

static void fill_vectors(double *a, double *b, long start, long count) {
    for (long k = 0; k < count; k++) {
        long g = start + k;
        a[k] = (double) (g & 1023L) * 0.5 + 1.0;
        b[k] = (double) ((g * 7L) & 1023L) * 0.25;
    }
}

static double local_dot(const double *a, const double *b, long count) {
    double s0 = 0.0;
    double s1 = 0.0;
    double s2 = 0.0;
    double s3 = 0.0;
    long i = 0;
    for (; i + 3 < count; i += 4) {
        s0 += a[i] * b[i];
        s1 += a[i + 1] * b[i + 1];
        s2 += a[i + 2] * b[i + 2];
        s3 += a[i + 3] * b[i + 3];
    }
    double sum = (s0 + s1) + (s2 + s3);
    for (; i < count; i++) {
        sum += a[i] * b[i];
    }
    return sum;
}

int main(int argc, char **argv) {
    MPI_Init(&argc, &argv);

    int rank = 0;
    int world_size = 1;
    MPI_Comm_rank(MPI_COMM_WORLD, &rank);
    MPI_Comm_size(MPI_COMM_WORLD, &world_size);

    long n = argc > 1 ? strtol(argv[1], NULL, 10) : 16777216L;
    int repetitions = argc > 2 ? atoi(argv[2]) : 35;
    int warmup = argc > 3 ? atoi(argv[3]) : 5;
    int hosts = argc > 4 ? atoi(argv[4]) : 3;

    if (n <= 0 || repetitions <= 0 || warmup < 0 || hosts <= 0) {
        if (rank == 0) {
            fprintf(stderr, "usage: mpi_dot <n> <repetitions> <warmup> <hosts>\n");
        }
        MPI_Finalize();
        return 1;
    }

    long base = n / world_size;
    long remainder = n % world_size;
    long start = (long) rank * base + (rank < remainder ? rank : remainder);
    long count = base + (rank < remainder ? 1 : 0);

    double *a = malloc((size_t) (count > 0 ? count : 1) * sizeof(double));
    double *b = malloc((size_t) (count > 0 ? count : 1) * sizeof(double));
    if (a == NULL || b == NULL) {
        fprintf(stderr, "rank %d: allocation failed\n", rank);
        MPI_Abort(MPI_COMM_WORLD, 1);
    }
    fill_vectors(a, b, start, count);

    for (int w = 0; w < warmup; w++) {
        double local = local_dot(a, b, count);
        double total = 0.0;
        MPI_Reduce(&local, &total, 1, MPI_DOUBLE, MPI_SUM, 0, MPI_COMM_WORLD);
    }

    for (int r = 0; r < repetitions; r++) {
        MPI_Barrier(MPI_COMM_WORLD);
        double begin = MPI_Wtime();
        double local = local_dot(a, b, count);
        double total = 0.0;
        MPI_Reduce(&local, &total, 1, MPI_DOUBLE, MPI_SUM, 0, MPI_COMM_WORLD);
        double end = MPI_Wtime();
        if (rank == 0) {
            printf("mpi,mpi-ranks-%d-hosts-%d,%ld,%d,%.6f,%.17g\n",
                   world_size, hosts, n, r, (end - begin) * 1000.0, total);
        }
    }

    free(a);
    free(b);
    MPI_Finalize();
    return 0;
}

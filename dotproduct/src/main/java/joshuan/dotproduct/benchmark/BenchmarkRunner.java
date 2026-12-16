package joshuan.dotproduct.benchmark;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import joshuan.dotproduct.CacheAwareDotProduct;
import joshuan.dotproduct.OpenMpDotProduct;
import joshuan.dotproduct.SequentialDotProduct;

public final class BenchmarkRunner {

    private BenchmarkRunner() {
    }

    public static void main(String[] args) throws IOException {
        int size = args.length > 0 ? Integer.parseInt(args[0]) : 16_777_216;
        int repetitions = args.length > 1 ? Integer.parseInt(args[1]) : 35;
        int warmup = args.length > 2 ? Integer.parseInt(args[2]) : 5;
        Path output = Path.of(args.length > 3 ? args[3] : "results/java_benchmarks.csv");

        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }

        double[] a = new double[size];
        double[] b = new double[size];
        Measurements.fill(a, b);

        try (PrintWriter out = new PrintWriter(
                new BufferedWriter(Files.newBufferedWriter(output, StandardCharsets.UTF_8)))) {
            out.println("variant,configuration,size,repetition,time_ms,result");

            Measurements.run(out, "sequential", "sequential", size, a, b,
                    new SequentialDotProduct(), repetitions, warmup);
            Measurements.run(out, "cache-aware", "cache-aware", size, a, b,
                    new CacheAwareDotProduct(), repetitions, warmup);

            for (int threads : threadCounts()) {
                Measurements.run(out, "openmp", "openmp-threads-" + threads, size, a, b,
                        new OpenMpDotProduct(threads), repetitions, warmup);
            }
        }
    }

    private static int[] threadCounts() {
        int processors = Runtime.getRuntime().availableProcessors();
        return new LinkedHashSet<>(List.of(1, 2, 4, 8, processors))
                .stream()
                .mapToInt(Integer::intValue)
                .toArray();
    }
}

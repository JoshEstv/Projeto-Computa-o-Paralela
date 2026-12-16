package joshuan.dotproduct.benchmark;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import joshuan.dotproduct.CacheAwareDotProduct;
import joshuan.dotproduct.DotProduct;
import joshuan.dotproduct.SequentialDotProduct;

public final class LocalityBenchmark {

    private static final int[] SIZES = {
            16_384, 65_536, 262_144, 1_048_576, 4_194_304, 16_777_216
    };
    private static final int WARMUP = 20;

    private LocalityBenchmark() {
    }

    public static void main(String[] args) throws IOException {
        int repetitions = args.length > 0 ? Integer.parseInt(args[0]) : 35;
        Path output = Path.of(args.length > 1 ? args[1] : "results/locality_benchmarks.csv");

        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }

        try (PrintWriter out = new PrintWriter(
                new BufferedWriter(Files.newBufferedWriter(output, StandardCharsets.UTF_8)))) {
            out.println("variant,configuration,size,repetition,time_ms,result");

            for (int size : SIZES) {
                double[] a = new double[size];
                double[] b = new double[size];
                Measurements.fill(a, b);
                runPair(out, size, a, b, "sequential", new SequentialDotProduct(),
                        repetitions);
                runPair(out, size, a, b, "cache-aware", new CacheAwareDotProduct(),
                        repetitions);
            }
        }
    }

    private static void runPair(PrintWriter out, int size, double[] a, double[] b,
                                String variant, DotProduct kernel, int repetitions) {
        Measurements.run(out, variant, variant, size, a, b, kernel, repetitions, WARMUP);
    }
}

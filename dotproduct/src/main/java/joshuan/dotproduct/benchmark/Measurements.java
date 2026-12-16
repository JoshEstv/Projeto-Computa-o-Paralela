package joshuan.dotproduct.benchmark;

import java.io.PrintWriter;
import java.util.Locale;
import joshuan.dotproduct.DotProduct;

final class Measurements {

    private Measurements() {
    }

    static void fill(double[] a, double[] b) {
        for (int i = 0; i < a.length; i++) {
            long g = i;
            a[i] = (double) (g & 1023L) * 0.5 + 1.0;
            b[i] = (double) ((g * 7L) & 1023L) * 0.25;
        }
    }

    static void run(PrintWriter out, String variant, String configuration, int size,
                    double[] a, double[] b, DotProduct kernel, int repetitions, int warmup) {
        double result = 0.0;
        for (int i = 0; i < warmup; i++) {
            result = kernel.compute(a, b);
        }
        for (int r = 0; r < repetitions; r++) {
            long start = System.nanoTime();
            result = kernel.compute(a, b);
            long elapsed = System.nanoTime() - start;
            out.printf(Locale.ROOT, "%s,%s,%d,%d,%.6f,%.17g%n",
                    variant, configuration, size, r, elapsed / 1e6, result);
        }
        out.flush();
    }
}

package joshuan.dotproduct;

public final class OpenMpDotProduct implements DotProduct {

    static {
        System.loadLibrary("openmp_dot");
    }

    private final int threads;

    public OpenMpDotProduct(int threads) {
        if (threads <= 0) {
            throw new IllegalArgumentException("Thread count must be positive");
        }
        this.threads = threads;
    }

    public int threads() {
        return threads;
    }

    @Override
    public double compute(double[] a, double[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("Vectors must have the same length");
        }
        return multiplyAdd(a, b, threads);
    }

    private native double multiplyAdd(double[] a, double[] b, int threads);
}

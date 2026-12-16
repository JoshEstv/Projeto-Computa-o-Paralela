package joshuan.dotproduct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import joshuan.dotproduct.generated.CacheProfile;
import org.junit.jupiter.api.Test;

class DotProductTest {

    @Test
    void computesKnownValues() {
        double[] a = {1.0, 2.0, 3.0};
        double[] b = {4.0, 5.0, 6.0};
        assertEquals(32.0, new SequentialDotProduct().compute(a, b), 1e-12);
        assertEquals(32.0, new CacheAwareDotProduct().compute(a, b), 1e-12);
        assertEquals(32.0, new OpenMpDotProduct(2).compute(a, b), 1e-12);
    }

    @Test
    void handlesEmptyVectors() {
        double[] empty = new double[0];
        assertEquals(0.0, new SequentialDotProduct().compute(empty, empty), 0.0);
        assertEquals(0.0, new CacheAwareDotProduct().compute(empty, empty), 0.0);
        assertEquals(0.0, new OpenMpDotProduct(2).compute(empty, empty), 0.0);
    }

    @Test
    void rejectsDifferentLengths() {
        double[] a = new double[3];
        double[] b = new double[4];
        assertThrows(IllegalArgumentException.class, () -> new SequentialDotProduct().compute(a, b));
        assertThrows(IllegalArgumentException.class, () -> new CacheAwareDotProduct().compute(a, b));
        assertThrows(IllegalArgumentException.class, () -> new OpenMpDotProduct(2).compute(a, b));
    }

    @Test
    void cacheAwareHandlesBlockBoundaries() {
        int block = CacheAwareDotProduct.blockElements();
        assertTrue(block > 0);
        int[] lengths = {1, 3, 4, 5, block - 1, block, block + 1, block + 7, 100_003};
        for (int length : lengths) {
            double[] a = randomVector(length, 1);
            double[] b = randomVector(length, 2);
            double expected = reference(a, b);
            double actual = new CacheAwareDotProduct().compute(a, b);
            assertEquals(expected, actual, tolerance(expected), "length=" + length);
        }
    }

    @Test
    void openMpMatchesReferenceForSeveralThreadCounts() {
        int[] lengths = {1, 7, 1_000, 100_003};
        for (int length : lengths) {
            double[] a = randomVector(length, 3);
            double[] b = randomVector(length, 4);
            double expected = reference(a, b);
            for (int threads : new int[]{1, 2, 4, 8}) {
                double actual = new OpenMpDotProduct(threads).compute(a, b);
                assertEquals(expected, actual, tolerance(expected),
                        "length=" + length + ", threads=" + threads);
            }
        }
    }

    @Test
    void openMpRejectsInvalidThreadCount() {
        assertThrows(IllegalArgumentException.class, () -> new OpenMpDotProduct(0));
        assertThrows(IllegalArgumentException.class, () -> new OpenMpDotProduct(-1));
    }

    @Test
    void generatedCacheProfileHasConsistentHierarchy() {
        assertTrue(CacheProfile.CACHE_LINE_BYTES > 0);
        assertTrue(CacheProfile.L1D_BYTES > 0);
        assertTrue(CacheProfile.L2_BYTES >= CacheProfile.L1D_BYTES);
        assertTrue(CacheProfile.L3_BYTES >= CacheProfile.L2_BYTES);
        assertTrue(CacheAwareDotProduct.blockElements() >= 4);
    }

    private static double[] randomVector(int length, long seed) {
        Random random = new Random(seed);
        double[] values = new double[length];
        for (int i = 0; i < length; i++) {
            values[i] = random.nextDouble() * 2.0 - 1.0;
        }
        return values;
    }

    private static double reference(double[] a, double[] b) {
        double sum = 0.0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }

    private static double tolerance(double expected) {
        return 1e-9 * Math.max(1.0, Math.abs(expected));
    }
}

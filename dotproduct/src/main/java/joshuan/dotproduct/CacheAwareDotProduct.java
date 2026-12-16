package joshuan.dotproduct;

import joshuan.cache.GenerateCacheProfile;
import joshuan.dotproduct.generated.CacheProfile;

@GenerateCacheProfile(packageName = "joshuan.dotproduct.generated", className = "CacheProfile")
public final class CacheAwareDotProduct implements DotProduct {

    private static final int UNROLL = 4;
    private static final int LINE_ELEMENTS =
            Math.max(1, CacheProfile.CACHE_LINE_BYTES / Double.BYTES);
    private static final int BLOCK_ALIGNMENT = UNROLL * LINE_ELEMENTS;
    private static final int BLOCK_ELEMENTS = computeBlockElements();

    private static int computeBlockElements() {
        // Both input tiles must fit in half of L1d, leaving room for the stack and other data.
        int elementsInHalfL1 = (CacheProfile.L1D_BYTES / 2) / (2 * Double.BYTES);
        int aligned = elementsInHalfL1 - (elementsInHalfL1 % BLOCK_ALIGNMENT);
        return Math.max(BLOCK_ALIGNMENT, aligned);
    }

    static int blockElements() {
        return BLOCK_ELEMENTS;
    }

    @Override
    public double compute(double[] a, double[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("Vectors must have the same length");
        }
        int length = a.length;
        double total = 0.0;
        for (int blockStart = 0; blockStart < length; blockStart += BLOCK_ELEMENTS) {
            int blockEnd = Math.min(blockStart + BLOCK_ELEMENTS, length);
            double s0 = 0.0;
            double s1 = 0.0;
            double s2 = 0.0;
            double s3 = 0.0;
            int i = blockStart;
            for (; i + UNROLL - 1 < blockEnd; i += UNROLL) {
                s0 += a[i] * b[i];
                s1 += a[i + 1] * b[i + 1];
                s2 += a[i + 2] * b[i + 2];
                s3 += a[i + 3] * b[i + 3];
            }
            double blockSum = (s0 + s1) + (s2 + s3);
            for (; i < blockEnd; i++) {
                blockSum += a[i] * b[i];
            }
            total += blockSum;
        }
        return total;
    }
}

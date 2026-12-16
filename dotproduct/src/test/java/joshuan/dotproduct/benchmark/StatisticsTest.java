package joshuan.dotproduct.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class StatisticsTest {

    @Test
    void computesMeanStandardDeviationAndConfidenceInterval() {
        double[] samples = {1.0, 2.0, 3.0, 4.0, 5.0};
        Statistics.Summary summary = Statistics.summarize(samples);

        assertEquals(5, summary.count());
        assertEquals(3.0, summary.mean(), 1e-12);
        assertEquals(Math.sqrt(2.5), summary.stdDev(), 1e-12);
        double expectedHalfWidth = 2.776445105 * Math.sqrt(2.5) / Math.sqrt(5.0);
        assertEquals(expectedHalfWidth, summary.ci95HalfWidth(), 1e-6);
    }

    @Test
    void computesConfidenceIntervalForTwoSamples() {
        double[] samples = {1.0, 2.0};
        Statistics.Summary summary = Statistics.summarize(samples);

        assertEquals(1.5, summary.mean(), 1e-12);
        assertEquals(Math.sqrt(0.5), summary.stdDev(), 1e-12);
        double expectedHalfWidth = 12.706204736 * Math.sqrt(0.5) / Math.sqrt(2.0);
        assertEquals(expectedHalfWidth, summary.ci95HalfWidth(), 1e-3);
    }

    @Test
    void rejectsTooFewSamples() {
        assertThrows(IllegalArgumentException.class,
                () -> Statistics.summarize(new double[0]));
        assertThrows(IllegalArgumentException.class,
                () -> Statistics.summarize(new double[]{1.0}));
    }
}

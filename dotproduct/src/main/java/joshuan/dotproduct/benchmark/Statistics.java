package joshuan.dotproduct.benchmark;

import org.apache.commons.math3.distribution.TDistribution;

public final class Statistics {

    public record Summary(int count, double mean, double stdDev, double ci95HalfWidth) {
    }

    private Statistics() {
    }

    public static Summary summarize(double[] samples) {
        if (samples.length < 2) {
            throw new IllegalArgumentException("At least two samples are required");
        }
        double mean = 0.0;
        for (double sample : samples) {
            mean += sample;
        }
        mean /= samples.length;

        double squaredDeviations = 0.0;
        for (double sample : samples) {
            double deviation = sample - mean;
            squaredDeviations += deviation * deviation;
        }
        double stdDev = Math.sqrt(squaredDeviations / (samples.length - 1));

        TDistribution distribution = new TDistribution(samples.length - 1);
        double tCritical = distribution.inverseCumulativeProbability(0.975);
        double halfWidth = tCritical * stdDev / Math.sqrt(samples.length);
        return new Summary(samples.length, mean, stdDev, halfWidth);
    }
}

package joshuan.dotproduct.benchmark;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Summarize {

    private static final class Group {
        final String variant;
        final String configuration;
        final int size;
        final List<Double> times = new ArrayList<>();
        String result = "";

        Group(String variant, String configuration, int size) {
            this.variant = variant;
            this.configuration = configuration;
            this.size = size;
        }
    }

    private Summarize() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            System.err.println("usage: Summarize <csv>...");
            System.exit(2);
        }

        Map<String, Group> groups = new LinkedHashMap<>();
        for (String arg : args) {
            readCsv(Path.of(arg), groups);
        }

        Map<Integer, Double> sequentialMeans = new HashMap<>();
        Map<String, Statistics.Summary> summaries = new LinkedHashMap<>();
        for (Map.Entry<String, Group> entry : groups.entrySet()) {
            Group group = entry.getValue();
            double[] samples = group.times.stream().mapToDouble(Double::doubleValue).toArray();
            Statistics.Summary summary = Statistics.summarize(samples);
            summaries.put(entry.getKey(), summary);
            if (group.variant.equals("sequential")) {
                sequentialMeans.merge(group.size, summary.mean(), Math::min);
            }
        }

        System.out.println("variant,configuration,size,repetitions,mean_ms,std_ms,"
                + "ci95_half_ms,ci95_low_ms,ci95_high_ms,speedup_vs_sequential,result");
        for (Map.Entry<String, Group> entry : groups.entrySet()) {
            Group group = entry.getValue();
            Statistics.Summary summary = summaries.get(entry.getKey());
            Double sequentialMean = sequentialMeans.get(group.size);
            String speedup = sequentialMean == null
                    ? ""
                    : String.format(Locale.ROOT, "%.4f", sequentialMean / summary.mean());
            System.out.printf(Locale.ROOT,
                    "%s,%s,%d,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%s,%s%n",
                    group.variant, group.configuration, group.size, summary.count(),
                    summary.mean(), summary.stdDev(), summary.ci95HalfWidth(),
                    summary.mean() - summary.ci95HalfWidth(),
                    summary.mean() + summary.ci95HalfWidth(),
                    speedup, group.result);
        }
    }

    private static void readCsv(Path path, Map<String, Group> groups) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("variant,")) {
                continue;
            }
            String[] columns = line.split(",", -1);
            if (columns.length != 6) {
                continue;
            }
            String variant = columns[0];
            String configuration = columns[1];
            int size = Integer.parseInt(columns[2]);
            String key = variant + "|" + configuration + "|" + size;
            Group group = groups.computeIfAbsent(key,
                    ignored -> new Group(variant, configuration, size));
            group.times.add(Double.parseDouble(columns[4]));
            group.result = columns[5];
        }
    }
}

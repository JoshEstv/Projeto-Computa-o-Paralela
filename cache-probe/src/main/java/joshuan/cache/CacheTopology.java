package joshuan.cache;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Cache hierarchy read from Linux sysfs. All sizes are in bytes.
 */
public record CacheTopology(
        int lineBytes,
        int l1dBytes,
        int l1iBytes,
        int l2Bytes,
        int l3Bytes) {

    public static final Path DEFAULT_SYSFS_ROOT = Path.of("/sys/devices/system/cpu/cpu0/cache");

    public static CacheTopology discover() throws IOException {
        return discover(DEFAULT_SYSFS_ROOT);
    }

    static CacheTopology discover(Path sysfsRoot) throws IOException {
        if (!Files.isDirectory(sysfsRoot)) {
            throw new IOException("Linux sysfs cache directory not found: " + sysfsRoot);
        }

        int lineBytes = 0;
        int l1d = 0;
        int l1i = 0;
        int l2 = 0;
        int l3 = 0;

        List<Path> indexes = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(sysfsRoot, "index*")) {
            stream.forEach(indexes::add);
        }
        indexes.sort(Comparator.comparing(Path::getFileName));

        for (Path index : indexes) {
            int level = Integer.parseInt(readTrimmed(index.resolve("level")));
            String type = readTrimmed(index.resolve("type"));
            int size = parseSize(readTrimmed(index.resolve("size")));
            int line = Integer.parseInt(readTrimmed(index.resolve("coherency_line_size")));

            if (lineBytes == 0) {
                lineBytes = line;
            }
            if (level == 1 && type.equalsIgnoreCase("Data")) {
                l1d = size;
            } else if (level == 1 && type.equalsIgnoreCase("Instruction")) {
                l1i = size;
            } else if (level == 2) {
                l2 = size;
            } else if (level == 3) {
                l3 = size;
            }
        }

        if (lineBytes <= 0 || l1d <= 0 || l2 <= 0) {
            throw new IOException("Incomplete cache topology under " + sysfsRoot);
        }
        return new CacheTopology(lineBytes, l1d, l1i, l2, l3);
    }

    private static String readTrimmed(Path file) throws IOException {
        return Files.readString(file).trim();
    }

    static int parseSize(String value) {
        String text = value.trim().toUpperCase();
        long multiplier = 1;
        char unit = text.charAt(text.length() - 1);
        if (unit == 'K' || unit == 'M' || unit == 'G') {
            int suffix = unit == 'K' ? 1 : unit == 'M' ? 2 : 3;
            multiplier = 1L << (10 * suffix);
            text = text.substring(0, text.length() - 1);
        }
        long bytes = Long.parseLong(text) * multiplier;
        if (bytes <= 0 || bytes > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Unsupported cache size: " + value);
        }
        return (int) bytes;
    }
}

package joshuan.cache;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class CacheTopologyTest {

    @Test
    void parsesSysfsSizeSuffixes() {
        assertEquals(49_152, CacheTopology.parseSize("48K"));
        assertEquals(1_310_720, CacheTopology.parseSize("1280K"));
        assertEquals(12_582_912, CacheTopology.parseSize("12288K"));
        assertEquals(49_152, CacheTopology.parseSize("49152"));
        assertEquals(1_048_576, CacheTopology.parseSize("1M"));
    }

    @Test
    void discoversCacheTopologyOnLinux() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(CacheTopology.DEFAULT_SYSFS_ROOT));
        CacheTopology topology = CacheTopology.discover();
        assertTrue(topology.lineBytes() > 0);
        assertTrue(topology.l1dBytes() > 0);
        assertTrue(topology.l2Bytes() >= topology.l1dBytes());
        assertTrue(topology.l3Bytes() >= topology.l2Bytes());
    }

    @Test
    void failsWhenSysfsIsMissing() {
        Path missing = Path.of("does-not-exist-cache-root");
        assertThrows(IOException.class, () -> CacheTopology.discover(missing));
    }
}

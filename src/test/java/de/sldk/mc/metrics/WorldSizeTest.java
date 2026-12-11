package de.sldk.mc.metrics;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import de.sldk.mc.testing.Samples;
import io.prometheus.metrics.model.registry.PrometheusRegistry;
import java.io.*;
import java.nio.file.*;
import java.util.Random;
import net.bytebuddy.utility.RandomString;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

public class WorldSizeTest {

    private static final String METRIC_NAME = "mc_world_size";
    private static final String[] METRIC_LABELS = { "world" };

    private WorldSize worldSizeMetric;

    @TempDir
    private Path path;
    private File file;
    private World world;

    @BeforeEach
    public void beforeEach() {
        worldSizeMetric = new WorldSize(mock(Plugin.class));
        worldSizeMetric.enable();
    }

    @AfterEach
    public void afterEach() {
        PrometheusRegistry.defaultRegistry.clear();
    }

    @Test
    public void doesNotThrowIfFileDoesNotExist() {
        givenWorldFileDoesNotExist();
        assertDoesNotThrow(() -> worldSizeMetric.collect(world));
    }

    @Test
    public void doesNotPopulateMetricIfFileDoesNotExist() {
        givenWorldFileDoesNotExist();
        worldSizeMetric.collect(world);
        assertMetricIsEmpty();
    }

    @Test
    public void setsMetricWithCorrectNameAndLabel() {
        String worldName = new RandomString(10).nextString();
        givenWorldFileExists(worldName);
        worldSizeMetric.collect(world);
        assertNotNull(getMetricValue(worldName));
    }

    @Test
    public void setsCorrectWorldSizeValue() throws IOException {
        String worldName = new RandomString(10).nextString();
        int worldSize = new Random().ints(128, 1024).findFirst().getAsInt();
        givenWorldFileExists(worldName, worldSize);
        worldSizeMetric.collect(world);
        Double value = getMetricValue(worldName);
        assertEquals(worldSize, value.longValue());
    }

    private Double getMetricValue(String worldName) {
        return Samples.getSampleValue(
                METRIC_NAME,
                METRIC_LABELS,
                new String[] { worldName }
                );
    }

    private void assertMetricIsEmpty() {
        assertNull(Samples.getSampleValue(METRIC_NAME));
    }

    private void givenWorldFileDoesNotExist() {
        String worldName = "some_file_that_surely_does_not_exist_"  + new RandomString(10).nextString();
        file = mock(File.class);
        world = mock(World.class);

        when(file.toPath()).thenReturn(path);
        when(world.getWorldFolder()).thenReturn(file);
        when(world.getName()).thenReturn(worldName);
    }

    private void givenWorldFileExists(String worldName, int worldSize) throws IOException {
        givenWorldFileExists(worldName);
        String filename = new RandomString(10).nextString();
        File f = path.resolve(filename).toFile();
        try (FileWriter writer = new FileWriter(f)) {
            writer.write(new RandomString(worldSize).nextString());
        }
    }

    private void givenWorldFileExists(String worldName) {
        file = path.toFile();
        world = mock(World.class);

        when(world.getWorldFolder()).thenReturn(file);
        when(world.getName()).thenReturn(worldName);
    }
}

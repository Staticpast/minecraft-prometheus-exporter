package de.sldk.mc.metrics.folia;

import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jetbrains.annotations.Nullable;

/**
 * The tick data of all Folia regions. When it cannot be read, there are no values and the log has one warning. This
 * class never reports a made-up value.
 */
public class FoliaRegions {

    private static final double MAX_TPS = 20;

    private static FoliaRegions instance;

    private final Logger logger;
    private RegionTickReader reader;

    private FoliaRegions(Logger logger) {
        this.logger = logger;
    }

    /**
     * Call this after the worlds are loaded.
     *
     * @return the instance that all metrics share, or null when the server is not Folia
     */
    @Nullable
    public static synchronized FoliaRegions get(Logger logger) {
        if (instance == null && ReflectionRegionTickReader.isFolia()) {
            instance = create(logger, ReflectionRegionTickReader::new);
        }
        return instance;
    }

    static FoliaRegions create(Logger logger, ReaderFactory factory) {
        FoliaRegions regions = new FoliaRegions(logger);
        try {
            regions.reader = factory.create();
        } catch (ReflectiveOperationException | RuntimeException e) {
            regions.disable(e);
        }
        return regions;
    }

    /**
     * @return the mean of the TPS of each region over the last 15 seconds, or empty when there are no values
     */
    public OptionalDouble getAverageTps() {
        // A region that catches up after a lag spike ticks faster than 20 TPS.
        return read(RegionTickReader::readTps).stream()
                .mapToDouble(tps -> Math.min(tps, MAX_TPS))
                .average();
    }

    /**
     * Folia includes a tick that is still running, with its duration so far. Thus the longest duration shows a region
     * that is stuck, and the shortest duration can be the start of a normal tick.
     *
     * @return the duration in nanoseconds of each tick of each region over the last 5 seconds
     */
    public long[] getTickDurations() {
        return read(RegionTickReader::readTickDurations).stream()
                .flatMapToLong(Arrays::stream)
                .toArray();
    }

    private synchronized <T> List<T> read(Read<T> read) {
        if (reader == null) {
            return List.of();
        }
        try {
            return read.from(reader);
        } catch (ReflectiveOperationException | RuntimeException e) {
            disable(e);
            return List.of();
        }
    }

    private void disable(Exception e) {
        reader = null;
        logger.log(Level.WARNING, "Cannot read the tick data of the Folia regions. mc_tps is the TPS of the global"
                + " region, and mc_tick_duration_* have no values.", e);
    }

    interface ReaderFactory {
        RegionTickReader create() throws ReflectiveOperationException;
    }

    private interface Read<T> {
        List<T> from(RegionTickReader reader) throws ReflectiveOperationException;
    }
}

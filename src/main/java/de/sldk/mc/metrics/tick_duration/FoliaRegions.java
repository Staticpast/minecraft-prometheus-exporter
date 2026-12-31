package de.sldk.mc.metrics.tick_duration;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

/**
 * Reads the tick reports of all Folia regions. Folia has no API that lists the regions, so this class uses reflection
 * on Folia's internals. When they change, there are no values: this class never reports a made-up value.
 */
public class FoliaRegions {

    private static final String PACKAGE = "io.papermc.paper.threadedregions.";
    private static final double MAX_TPS = 20;

    private final Logger logger;
    private final Method getHandle;
    private final Field regioniser;
    private final Method computeForAllRegions;
    private final Method getData;
    private final Method getSchedulingHandle;
    private final Method getTickReport5s;
    private final Method getTickReport15s;
    private final Method tpsData;
    private final Method timePerTickData;
    private final Method rawData;
    private final Method segmentAll;
    private final Method average;

    private boolean failureLogged = false;

    private FoliaRegions(Logger logger) throws ReflectiveOperationException {
        this.logger = logger;
        getHandle = Bukkit.getServer().getWorlds().getFirst().getClass().getMethod("getHandle");
        regioniser = getHandle.getReturnType().getField("regioniser");
        computeForAllRegions = regioniser.getType().getMethod("computeForAllRegions", Consumer.class);
        getData = Class.forName(PACKAGE + "ThreadedRegionizer$ThreadedRegion").getMethod("getData");
        getSchedulingHandle =
                Class.forName(PACKAGE + "TickRegions$TickRegionData").getMethod("getRegionSchedulingHandle");
        getTickReport5s = getSchedulingHandle.getReturnType().getMethod("getTickReport5s", long.class);
        getTickReport15s = getSchedulingHandle.getReturnType().getMethod("getTickReport15s", long.class);
        tpsData = getTickReport15s.getReturnType().getMethod("tpsData");
        timePerTickData = getTickReport5s.getReturnType().getMethod("timePerTickData");
        rawData = timePerTickData.getReturnType().getMethod("rawData");
        segmentAll = tpsData.getReturnType().getMethod("segmentAll");
        average = segmentAll.getReturnType().getMethod("average");
    }

    /**
     * @return null when the server is not Folia, or when Folia's internals are not as expected
     */
    @Nullable
    public static FoliaRegions create(Logger logger) {
        try {
            Class.forName(PACKAGE + "RegionizedServer");
        } catch (ClassNotFoundException e) {
            return null;
        }
        try {
            return new FoliaRegions(logger);
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.log(Level.WARNING, "Cannot read the tick data of the Folia regions", e);
            return null;
        }
    }

    /**
     * @return the mean of the TPS of each region over the last 15 seconds, or empty when no region has ticked
     */
    public OptionalDouble getAverageTps() {
        try {
            List<Double> tps = new ArrayList<>();
            for (Object report : getReports(getTickReport15s)) {
                // A region that catches up after a lag spike ticks faster than 20 TPS.
                double regionTps = (double) average.invoke(segmentAll.invoke(tpsData.invoke(report)));
                tps.add(Math.min(regionTps, MAX_TPS));
            }
            return tps.stream().mapToDouble(Double::doubleValue).average();
        } catch (ReflectiveOperationException | RuntimeException e) {
            logFailure(e);
            return OptionalDouble.empty();
        }
    }

    /**
     * @return the duration in nanoseconds of each tick of each region over the last 5 seconds
     */
    public long[] getTickDurations() {
        try {
            List<long[]> durations = new ArrayList<>();
            for (Object report : getReports(getTickReport5s)) {
                durations.add((long[]) rawData.invoke(timePerTickData.invoke(report)));
            }
            return durations.stream().flatMapToLong(Arrays::stream).toArray();
        } catch (ReflectiveOperationException | RuntimeException e) {
            logFailure(e);
            return new long[0];
        }
    }

    private List<Object> getReports(Method getTickReport) throws ReflectiveOperationException {
        // Folia holds the region lock while it calls the consumer, so the reports are read after that.
        List<Object> regions = new ArrayList<>();
        Consumer<Object> addRegion = regions::add;
        for (World world : Bukkit.getServer().getWorlds()) {
            computeForAllRegions.invoke(regioniser.get(getHandle.invoke(world)), addRegion);
        }

        long now = System.nanoTime();
        List<Object> reports = new ArrayList<>();
        for (Object region : regions) {
            // The report is null when the region has not ticked in the interval.
            Object report = getTickReport.invoke(getSchedulingHandle.invoke(getData.invoke(region)), now);
            if (report != null) {
                reports.add(report);
            }
        }
        return reports;
    }

    private void logFailure(Exception e) {
        if (!failureLogged) {
            failureLogged = true;
            logger.log(Level.WARNING, "Failed to read the tick data of the Folia regions", e);
        }
    }
}

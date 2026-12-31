package de.sldk.mc.metrics.folia;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.World;

/**
 * Folia has no API that lists the regions, so this class uses reflection on Folia's internals.
 */
class ReflectionRegionTickReader implements RegionTickReader {

    private static final String PACKAGE = "io.papermc.paper.threadedregions.";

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

    ReflectionRegionTickReader() throws ReflectiveOperationException {
        getHandle = Bukkit.getWorlds().getFirst().getClass().getMethod("getHandle");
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

    static boolean isFolia() {
        try {
            Class.forName(PACKAGE + "RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    @Override
    public List<Double> readTps() throws ReflectiveOperationException {
        List<Double> tps = new ArrayList<>();
        for (Object report : getReports(getTickReport15s)) {
            tps.add((Double) average.invoke(segmentAll.invoke(tpsData.invoke(report))));
        }
        return tps;
    }

    @Override
    public List<long[]> readTickDurations() throws ReflectiveOperationException {
        List<long[]> durations = new ArrayList<>();
        for (Object report : getReports(getTickReport5s)) {
            durations.add((long[]) rawData.invoke(timePerTickData.invoke(report)));
        }
        return durations;
    }

    private List<Object> getReports(Method getTickReport) throws ReflectiveOperationException {
        // Folia holds the region lock while it calls the consumer, so the reports are read after that.
        List<Object> regions = new ArrayList<>();
        Consumer<Object> addRegion = regions::add;
        for (World world : Bukkit.getWorlds()) {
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
}

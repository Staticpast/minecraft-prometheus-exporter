package de.sldk.mc.metrics.folia;

import java.util.List;

/**
 * Reads the tick data of the regions that ticked recently. Each list has one item for each region.
 */
interface RegionTickReader {

    /**
     * @return the TPS over the last 15 seconds
     */
    List<Double> readTps() throws ReflectiveOperationException;

    /**
     * @return the tick durations in nanoseconds over the last 5 seconds
     */
    List<long[]> readTickDurations() throws ReflectiveOperationException;
}

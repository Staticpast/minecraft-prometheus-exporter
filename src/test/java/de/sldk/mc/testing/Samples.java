package de.sldk.mc.testing;

import io.prometheus.metrics.model.registry.PrometheusRegistry;
import io.prometheus.metrics.model.snapshots.CounterSnapshot;
import io.prometheus.metrics.model.snapshots.GaugeSnapshot;
import io.prometheus.metrics.model.snapshots.Labels;
import io.prometheus.metrics.model.snapshots.MetricSnapshot;

/**
 * Reads the value of a sample from the default registry.
 */
public final class Samples {

    private Samples() {
    }

    /**
     * Returns the value of the gauge or counter sample, or null when the sample does not exist.
     */
    public static Double getSampleValue(String name, String[] labelNames, String[] labelValues) {
        Labels expected = Labels.of(labelNames, labelValues);
        for (MetricSnapshot snapshot : PrometheusRegistry.defaultRegistry.scrape()) {
            if (snapshot instanceof GaugeSnapshot gauge && gauge.getMetadata().getPrometheusName().equals(name)) {
                for (var dataPoint : gauge.getDataPoints()) {
                    if (dataPoint.getLabels().equals(expected)) {
                        return dataPoint.getValue();
                    }
                }
            }
            if (snapshot instanceof CounterSnapshot counter
                    && (counter.getMetadata().getPrometheusName() + "_total").equals(name)) {
                for (var dataPoint : counter.getDataPoints()) {
                    if (dataPoint.getLabels().equals(expected)) {
                        return dataPoint.getValue();
                    }
                }
            }
        }
        return null;
    }

    public static Double getSampleValue(String name) {
        return getSampleValue(name, new String[0], new String[0]);
    }
}

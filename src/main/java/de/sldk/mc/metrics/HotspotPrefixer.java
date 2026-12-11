package de.sldk.mc.metrics;

import io.prometheus.metrics.model.registry.MultiCollector;
import io.prometheus.metrics.model.registry.PrometheusRegistry;
import io.prometheus.metrics.model.snapshots.CounterSnapshot;
import io.prometheus.metrics.model.snapshots.GaugeSnapshot;
import io.prometheus.metrics.model.snapshots.MetricMetadata;
import io.prometheus.metrics.model.snapshots.MetricSnapshot;
import io.prometheus.metrics.model.snapshots.MetricSnapshots;
import io.prometheus.metrics.model.snapshots.SummarySnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Collects the JVM metrics of the Prometheus client and adds the "mc_" prefix to their names.
 * <p>
 * The client registers the JVM metrics only in a registry. Thus this class registers them in a private registry and
 * renames the snapshots of that registry.
 * <p>
 * A JVM can refuse to give a value. For example, Azul Zing throws {@link UnsupportedOperationException} for deadlocked
 * threads (upstream issue #197). In that case the collector logs the error once and returns no metrics, so that the
 * scrape does not fail.
 */
public final class HotspotPrefixer implements MultiCollector {

    private final PrometheusRegistry source = new PrometheusRegistry();
    private final Logger logger;
    private final AtomicBoolean failureLogged = new AtomicBoolean();

    public HotspotPrefixer(Logger logger, Consumer<PrometheusRegistry> registerJvmMetrics) {
        this.logger = logger;
        registerJvmMetrics.accept(source);
    }

    @Override
    public MetricSnapshots collect() {
        MetricSnapshots snapshots;
        try {
            snapshots = source.scrape();
        } catch (RuntimeException e) {
            if (failureLogged.compareAndSet(false, true)) {
                logger.log(Level.WARNING, "The JVM does not give its metrics: " + e);
                logger.log(Level.FINE, "The JVM does not give its metrics", e);
            }
            return new MetricSnapshots();
        }
        return prefix(snapshots);
    }

    private static MetricSnapshots prefix(MetricSnapshots snapshots) {
        List<MetricSnapshot> prefixed = new ArrayList<>(snapshots.size());
        for (MetricSnapshot snapshot : snapshots) {
            prefixed.add(prefix(snapshot));
        }
        return new MetricSnapshots(prefixed);
    }

    private static MetricSnapshot prefix(MetricSnapshot snapshot) {
        MetricMetadata metadata = prefix(snapshot.getMetadata());
        if (snapshot instanceof GaugeSnapshot gauge) {
            var dataPoints = gauge.getDataPoints().stream()
                    .map(d -> new GaugeSnapshot.GaugeDataPointSnapshot(d.getValue(), d.getLabels(), d.getExemplar(),
                            d.getScrapeTimestampMillis()))
                    .toList();
            return new GaugeSnapshot(metadata, dataPoints);
        }
        if (snapshot instanceof CounterSnapshot counter) {
            var dataPoints = counter.getDataPoints().stream()
                    .map(d -> new CounterSnapshot.CounterDataPointSnapshot(d.getValue(), d.getLabels(), d.getExemplar(),
                            d.getCreatedTimestampMillis(), d.getScrapeTimestampMillis()))
                    .toList();
            return new CounterSnapshot(metadata, dataPoints);
        }
        if (snapshot instanceof SummarySnapshot summary) {
            var dataPoints = summary.getDataPoints().stream()
                    .map(d -> SummarySnapshot.SummaryDataPointSnapshot.builder()
                            .labels(d.getLabels())
                            .count(d.getCount())
                            .sum(d.getSum())
                            .quantiles(d.getQuantiles())
                            .build())
                    .toList();
            return new SummarySnapshot(metadata, dataPoints);
        }
        throw new IllegalArgumentException("Cannot add a prefix to a " + snapshot.getClass().getSimpleName());
    }

    private static MetricMetadata prefix(MetricMetadata metadata) {
        return new MetricMetadata(Metric.prefix(metadata.getName()), metadata.getHelp(), metadata.getUnit());
    }
}

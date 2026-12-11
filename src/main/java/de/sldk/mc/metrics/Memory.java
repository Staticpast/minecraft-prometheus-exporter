package de.sldk.mc.metrics;

import io.prometheus.metrics.core.metrics.Gauge;
import org.bukkit.plugin.Plugin;

public class Memory extends Metric {

    private static final Gauge MEMORY = Gauge.builder()
            .name(prefix("jvm_memory"))
            .help("JVM memory usage")
            .labelNames("type")
            .build();

    public Memory(Plugin plugin) {
        super(plugin, MEMORY);
    }

    @Override
    public void doCollect() {
        MEMORY.labelValues("max").set(Runtime.getRuntime().maxMemory());
        MEMORY.labelValues("free").set(Runtime.getRuntime().freeMemory());
        MEMORY.labelValues("allocated").set(Runtime.getRuntime().totalMemory());
    }

    @Override
    public boolean isAsyncCapable() {
        return true;
    }
}

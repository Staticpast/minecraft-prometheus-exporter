package de.sldk.mc.metrics;

import io.prometheus.metrics.instrumentation.jvm.JvmGarbageCollectorMetrics;
import org.bukkit.plugin.Plugin;

public class GarbageCollectorWrapper extends Metric {
    public GarbageCollectorWrapper(Plugin plugin) {
        super(plugin, new HotspotPrefixer(plugin.getLogger(), JvmGarbageCollectorMetrics.builder()::register));
    }

    @Override
    protected void doCollect() {}

    @Override
    public boolean isAsyncCapable() {
        return true;
    }
}

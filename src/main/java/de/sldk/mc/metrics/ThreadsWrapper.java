package de.sldk.mc.metrics;

import io.prometheus.metrics.instrumentation.jvm.JvmThreadsMetrics;
import org.bukkit.plugin.Plugin;

public class ThreadsWrapper extends Metric {
    public ThreadsWrapper(Plugin plugin) {
        super(plugin, new HotspotPrefixer(plugin.getLogger(), JvmThreadsMetrics.builder()::register));
    }

    @Override
    protected void doCollect() {}

    @Override
    public boolean isAsyncCapable() {
        return true;
    }
}

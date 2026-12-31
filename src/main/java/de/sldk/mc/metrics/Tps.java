package de.sldk.mc.metrics;

import de.sldk.mc.collectors.TpsCollector;
import de.sldk.mc.metrics.folia.FoliaRegions;
import io.prometheus.metrics.core.metrics.Gauge;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

public class Tps extends Metric {

    private static final Gauge TPS = Gauge.builder()
            .name(prefix("tps"))
            .help("Server TPS (ticks per second)")
            .build();

    private ScheduledTask task;
    private TpsCollector tpsCollector = new TpsCollector();
    @Nullable
    private final FoliaRegions foliaRegions;

    public Tps(Plugin plugin) {
        super(plugin, TPS);
        this.foliaRegions = FoliaRegions.get(plugin.getLogger());
    }

    /**
     * On Folia, the collector runs on the global region. Its TPS is the fallback when the other regions give
     * no values.
     */
    @Override
    public void enable() {
        super.enable();
        this.task = Bukkit.getGlobalRegionScheduler()
                .runAtFixedRate(getPlugin(), t -> tpsCollector.run(), 1, TpsCollector.POLL_INTERVAL);
    }

    @Override
    public void disable() {
        super.disable();
        if (task != null) {
            task.cancel();
        }
    }

    @Override
    public void doCollect() {
        double globalTps = tpsCollector.getAverageTPS();
        TPS.set(foliaRegions == null ? globalTps : foliaRegions.getAverageTps().orElse(globalTps));
    }
}

package de.sldk.mc.metrics;

import de.sldk.mc.utils.PathFileSize;
import io.prometheus.metrics.core.metrics.Gauge;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.util.logging.Logger;

public class WorldSize extends WorldMetric {

    private final Logger log;
    private static final Gauge WORLD_SIZE = Gauge.builder()
            .name(prefix("world_size"))
            .help("World size in bytes")
            .labelNames("world")
            .build();

    public WorldSize(Plugin plugin) {
        super(plugin, WORLD_SIZE);
        this.log = plugin.getLogger();
    }

    @Override
    protected void clear() {
        WORLD_SIZE.clear();
    }

    @Override
    public void collect(World world) {
        try {
            PathFileSize pathUtils = new PathFileSize(world.getWorldFolder().toPath());
            long size = pathUtils.getSize();
            String worldName = world.getName();
            WORLD_SIZE.labelValues(worldName).set(size);
        } catch (Throwable t) {
            log.throwing(this.getClass().getSimpleName(), "collect", t);
        }
    }

    @Override
    protected boolean isAsyncCapable() {
        return true;
    }
}

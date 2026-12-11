package de.sldk.mc.metrics;

import io.prometheus.metrics.core.metrics.Gauge;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

public class PlayersOnlineTotal extends WorldMetric {

    private static final Gauge PLAYERS_ONLINE = Gauge.builder()
            .name(prefix("players_online_total"))
            .help("Players currently online per world")
            .labelNames("world")
            .build();

    public PlayersOnlineTotal(Plugin plugin) {
        super(plugin, PLAYERS_ONLINE);
    }

    @Override
    protected void clear() {
    }

    @Override
    protected void collect(World world) {
        PLAYERS_ONLINE.labelValues(world.getName()).set(world.getPlayers().size());
    }

    @Override
    public boolean isAsyncCapable() {
        return true;
    }
}

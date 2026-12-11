package de.sldk.mc.metrics;

import io.prometheus.metrics.core.metrics.Gauge;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public class PlayersTotal extends Metric {

    private static final Gauge PLAYERS = Gauge.builder()
            .name(prefix("players_total"))
            .help("Unique players (online + offline)")
            .build();

    public PlayersTotal(Plugin plugin) {
        super(plugin, PLAYERS);
    }

    @Override
    public void doCollect() {
        PLAYERS.set(Bukkit.getOfflinePlayers().length);
    }

    @Override
    public boolean isAsyncCapable() {
        return true;
    }
}

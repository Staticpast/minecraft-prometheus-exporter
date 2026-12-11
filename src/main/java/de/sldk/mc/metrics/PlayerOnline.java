package de.sldk.mc.metrics;

import io.prometheus.metrics.core.metrics.Gauge;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

public class PlayerOnline extends PlayerMetric {

    private static final Gauge PLAYERS_WITH_NAMES = Gauge.builder()
            .name(prefix("player_online"))
            .help("Online state by player name")
            .labelNames("name", "uid")
            .build();

    public PlayerOnline(Plugin plugin) {
        super(plugin, PLAYERS_WITH_NAMES);
    }

    @Override
    public void collect(OfflinePlayer player) {
        PLAYERS_WITH_NAMES.labelValues(getNameOrUid(player), getUid(player)).set(player.isOnline() ? 1 : 0);
    }
}

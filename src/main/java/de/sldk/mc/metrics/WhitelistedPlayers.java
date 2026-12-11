package de.sldk.mc.metrics;

import io.prometheus.metrics.core.metrics.Gauge;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public class WhitelistedPlayers extends Metric {

    private static final Gauge PLAYERS = Gauge.builder()
            .name(prefix("whitelisted_players"))
            .help("players count on the white list")
            .build();

    public WhitelistedPlayers(Plugin plugin) {
        super(plugin, PLAYERS);
    }

    @Override
    public void doCollect() {
        PLAYERS.set(Bukkit.getWhitelistedPlayers().size());
    }

}

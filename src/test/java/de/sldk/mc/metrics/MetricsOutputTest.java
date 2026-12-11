package de.sldk.mc.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import io.prometheus.metrics.expositionformats.PrometheusTextFormatWriter;
import io.prometheus.metrics.model.registry.MultiCollector;
import io.prometheus.metrics.model.registry.PrometheusRegistry;
import io.prometheus.metrics.model.snapshots.MetricSnapshots;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

/**
 * Compares the text that the plugin gives to Prometheus with the names and types that dashboards and alerts use.
 * A change of a name or of a type breaks them, for example when the Prometheus client library changes.
 */
class MetricsOutputTest {

    private static final String WORLD = "world";

    /**
     * Each line is the name and the type of one metric. Keep this list the same, unless a release note says that a
     * metric changes.
     */
    private static final List<String> EXPECTED_TYPES = List.of(
            "mc_entities_total gauge",
            "mc_jvm_gc_collection_seconds summary",
            "mc_jvm_memory gauge",
            "mc_jvm_threads_current gauge",
            "mc_jvm_threads_daemon gauge",
            "mc_jvm_threads_deadlocked gauge",
            "mc_jvm_threads_deadlocked_monitor gauge",
            "mc_jvm_threads_peak gauge",
            "mc_jvm_threads_started_total counter",
            "mc_jvm_threads_state gauge",
            "mc_loaded_chunks_total gauge",
            "mc_player_online gauge",
            "mc_player_statistic gauge",
            "mc_players_online_total gauge",
            "mc_players_total gauge",
            "mc_tick_duration_average gauge",
            "mc_tick_duration_max gauge",
            "mc_tick_duration_median gauge",
            "mc_tick_duration_min gauge",
            "mc_tps gauge",
            "mc_villagers_total gauge",
            "mc_whitelisted_players gauge",
            "mc_world_size gauge");

    @TempDir
    private File worldFolder;

    private MockedStatic<Bukkit> bukkit;
    private Plugin plugin;
    private World world;

    @BeforeEach
    void setUp() {
        PrometheusRegistry.defaultRegistry.clear();
        plugin = mock(Plugin.class, RETURNS_DEEP_STUBS);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("MetricsOutputTest"));

        Entity zombie = mock(Entity.class);
        when(zombie.getType()).thenReturn(EntityType.ZOMBIE);
        Villager villager = mockVillager();
        world = mock(World.class);
        when(world.getName()).thenReturn(WORLD);
        when(world.getWorldFolder()).thenReturn(worldFolder);
        when(world.getEntities()).thenReturn(List.of(zombie));
        when(world.getPlayers()).thenReturn(List.of());
        when(world.getEntitiesByClass(Villager.class)).thenReturn(List.of(villager));

        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getWorlds).thenReturn(List.of(world));
        bukkit.when(Bukkit::getServer).thenReturn(mock(Server.class));
        bukkit.when(Bukkit::getGlobalRegionScheduler).thenReturn(mock(GlobalRegionScheduler.class));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
        PrometheusRegistry.defaultRegistry.clear();
    }

    @Test
    void every_metric_has_the_expected_name_and_type() throws Exception {
        fillMetrics();

        String output = scrape();

        List<String> types = output.lines()
                .filter(line -> line.startsWith("# TYPE "))
                .map(line -> line.substring("# TYPE ".length()))
                .sorted()
                .toList();
        assertThat(types).isEqualTo(EXPECTED_TYPES);
    }

    @Test
    void metrics_have_the_expected_labels() throws Exception {
        fillMetrics();

        String output = scrape();

        assertThat(output.lines().toList()).contains(
                "mc_tps 20.0",
                "mc_loaded_chunks_total{world=\"world\"} 0.0",
                "mc_players_online_total{world=\"world\"} 0.0",
                "mc_entities_total{alive=\"true\",spawnable=\"true\",type=\"zombie\",world=\"world\"} 1.0",
                "mc_villagers_total{level=\"1\",profession=\"farmer\",type=\"desert\",world=\"world\"} 1.0",
                "mc_jvm_memory{type=\"max\"} " + (double) Runtime.getRuntime().maxMemory(),
                "mc_jvm_threads_state{state=\"NEW\"} 0.0");
        assertThat(output.lines().filter(line -> line.startsWith("mc_jvm_gc_collection_seconds_count{gc=\"")))
                .isNotEmpty();
        assertThat(output.lines().filter(line -> line.startsWith("mc_jvm_gc_collection_seconds_sum{gc=\"")))
                .isNotEmpty();
        assertThat(output.lines().filter(line -> line.startsWith("mc_player_statistic{player_name=\"steve\"")))
                .isNotEmpty();
        assertThat(output.lines().filter(line -> line.startsWith("mc_player_online{name=\"steve\",uid=\"")))
                .isNotEmpty();
    }

    @Test
    void output_has_no_created_series_and_no_openmetrics_marker() throws Exception {
        fillMetrics();

        String output = scrape();

        assertThat(output).doesNotContain("_created").doesNotContain("# EOF");
    }

    @Test
    void a_jvm_that_refuses_its_metrics_does_not_fail_the_scrape() {
        var failing = new HotspotPrefixer(Logger.getLogger("MetricsOutputTest"), registry -> registry.register(
                new MultiCollector() {
                    @Override
                    public MetricSnapshots collect() {
                        throw new UnsupportedOperationException("Monitoring of Synchronizer Usage is not supported.");
                    }
                }));

        assertThat(failing.collect().size()).isZero();
    }

    private void fillMetrics() {
        Player player = mock(Player.class);
        when(player.getName()).thenReturn("steve");
        when(player.getStatistic(any(Statistic.class))).thenReturn(0);
        when(player.getStatistic(any(Statistic.class), any(Material.class))).thenReturn(0);
        when(player.getStatistic(any(Statistic.class), any(EntityType.class))).thenReturn(0);
        OfflinePlayer offlinePlayer = mock(OfflinePlayer.class);
        when(offlinePlayer.getUniqueId()).thenReturn(UUID.fromString("eab53112-b93f-11ea-b3de-0242ac130004"));
        when(offlinePlayer.getPlayer()).thenReturn(player);
        when(offlinePlayer.isOnline()).thenReturn(true);
        bukkit.when(Bukkit::getOfflinePlayers).thenReturn(new OfflinePlayer[] {offlinePlayer});
        bukkit.when(Bukkit::getWhitelistedPlayers).thenReturn(Set.of());

        List<Metric> metrics = List.of(
                new Entities(plugin), new GarbageCollectorWrapper(plugin), new LoadedChunks(plugin),
                new Memory(plugin), new PlayerOnline(plugin), new PlayerStatistics(plugin),
                new PlayersOnlineTotal(plugin), new PlayersTotal(plugin), new ThreadsWrapper(plugin),
                new TickDurationAverageCollector(plugin), new TickDurationMaxCollector(plugin),
                new TickDurationMedianCollector(plugin), new TickDurationMinCollector(plugin), new Tps(plugin),
                new Villagers(plugin), new WhitelistedPlayers(plugin), new WorldSize(plugin));
        for (Metric metric : metrics) {
            metric.enable();
            if (metric instanceof Villagers villagers) {
                villagers.doCollectAsync().join();
            } else {
                metric.doCollect();
            }
        }
    }

    private static String scrape() throws Exception {
        var out = new ByteArrayOutputStream();
        PrometheusTextFormatWriter.create().write(out, PrometheusRegistry.defaultRegistry.scrape());
        return out.toString(StandardCharsets.UTF_8);
    }

    private Villager mockVillager() {
        Villager.Type type = mock(Villager.Type.class);
        when(type.getKey()).thenReturn(NamespacedKey.minecraft("desert"));
        Villager.Profession profession = mock(Villager.Profession.class);
        when(profession.getKey()).thenReturn(NamespacedKey.minecraft("farmer"));
        Villager villager = mock(Villager.class);
        when(villager.getVillagerType()).thenReturn(type);
        when(villager.getProfession()).thenReturn(profession);
        when(villager.getVillagerLevel()).thenReturn(1);
        EntityScheduler scheduler = mock(EntityScheduler.class);
        when(villager.getScheduler()).thenReturn(scheduler);
        when(scheduler.run(eq(plugin), any(), any())).thenAnswer(invocation -> {
            invocation.<Consumer<ScheduledTask>>getArgument(1).accept(mock(ScheduledTask.class));
            return mock(ScheduledTask.class);
        });
        return villager;
    }
}

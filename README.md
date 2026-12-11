[![](https://img.shields.io/github/v/release/Staticpast/minecraft-prometheus-exporter?style=flat-square)](https://github.com/Staticpast/minecraft-prometheus-exporter/releases/latest)
[![](https://img.shields.io/github/actions/workflow/status/Staticpast/minecraft-prometheus-exporter/test.yml?branch=staticpast&style=flat-square)](https://github.com/Staticpast/minecraft-prometheus-exporter/actions/workflows/test.yml)
[![](https://img.shields.io/github/license/Staticpast/minecraft-prometheus-exporter?style=flat-square)](LICENSE.md)

# Minecraft Prometheus Exporter

A Paper plugin that exports Minecraft server metrics to Prometheus. It also runs on Folia.

This is the Staticpast build of the exporter. Staticpast maintains it for current Minecraft and Java versions, and it runs on the [SuegoFaults](https://github.com/Staticpast/SuegoFaults) servers. It started as a fork of [sladkoff/minecraft-prometheus-exporter](https://github.com/sladkoff/minecraft-prometheus-exporter), which has had no release since 3.1.2 (February 2025). [STATICPAST.md](STATICPAST.md) lists each change from upstream.

What this build gives you:

- Paper 26.x on Java 25.
- All metrics on Folia.
- Player names and statistics without file reads on the main thread.
- Statistics of offline players that stay current after a logout.
- The current Prometheus Java client (client_java 1.x) and Jetty 12.1, with no known advisories.
- One metric that fails does not fail the scrape.

## Quick start

1. Download `minecraft-prometheus-exporter-<version>-staticpast.jar` from the [latest release](https://github.com/Staticpast/minecraft-prometheus-exporter/releases/latest).
2. Put the JAR in the `plugins` folder of the server.
3. Start the server.

The metrics are at `http://localhost:9940/metrics`. The health check is at `http://localhost:9940/health`.

The first start writes `plugins/PrometheusExporter/config.yml`. Change the host, the port and the metrics there.

## Requirements

| Build                          | Server                  | Java |
|--------------------------------|-------------------------|------|
| `3.1.2-staticpast.2` and later | Paper or Folia 26.3     | 25   |
| Upstream 3.x                   | Bukkit 1.17.1 and later | 17   |

The first line of each release note gives the newest Minecraft version that the release is tested with, as `Minecraft up to: <version>`.

This build uses the Paper API. It does not run on Spigot or Bukkit.

## Configuration

```yml
# The HTTP server binds to localhost by default.
# If Prometheus runs on another host or in a container,
# set this to a reachable address, or to 0.0.0.0 for all interfaces.
host: localhost
# Change the port if another program uses it.
port: 9940
# Enable or disable each metric. A metric that is off by default
# can have a cost on a large server.
enable_metrics:
  entities_total: true
  villagers_total: true
  loaded_chunks_total: true
  jvm_memory: true
  players_online_total: true
  players_total: true
  whitelisted_players: false
  tps: true
  world_size: true
  jvm_threads: true
  jvm_gc: true
  tick_duration_median: true
  tick_duration_average: true
  tick_duration_min: false
  tick_duration_max: true
  player_online: false
  player_statistic: false
```

## Prometheus

Add a job to `scrape_configs`. Use a label to tell servers apart:

```yml
- job_name: minecraft
  static_configs:
    - targets: ["localhost:9940"]
      labels:
        server: survival
    - targets: ["localhost:9941"]
      labels:
        server: creative
```

Each server needs its own port in its `config.yml`.

## Metrics

| Metric                         | Description                                                           | Config key              |
|--------------------------------|-----------------------------------------------------------------------|-------------------------|
| `mc_players_total`             | Unique players (online and offline)                                   | `players_total`         |
| `mc_players_online_total`      | Online players per world                                              | `players_online_total`  |
| `mc_whitelisted_players`       | Players on the whitelist                                              | `whitelisted_players`   |
| `mc_loaded_chunks_total`       | Loaded chunks per world                                               | `loaded_chunks_total`   |
| `mc_entities_total`            | Loaded entities per world, type, alive and spawnable                  | `entities_total`        |
| `mc_villagers_total`           | Villagers per world, type, profession and level                       | `villagers_total`       |
| `mc_world_size`                | World size in bytes                                                   | `world_size`            |
| `mc_tps`                       | Ticks per second                                                      | `tps`                   |
| `mc_tick_duration_median`      | Median tick duration in nanoseconds (last 100 ticks)                  | `tick_duration_median`  |
| `mc_tick_duration_average`     | Average tick duration in nanoseconds (last 100 ticks)                 | `tick_duration_average` |
| `mc_tick_duration_min`         | Shortest tick duration in nanoseconds (last 100 ticks)                | `tick_duration_min`     |
| `mc_tick_duration_max`         | Longest tick duration in nanoseconds (last 100 ticks)                 | `tick_duration_max`     |
| `mc_jvm_memory`                | JVM memory: `max`, `free` and `allocated`                             | `jvm_memory`            |
| `mc_jvm_threads_*`             | JVM threads: current, daemon, peak, started, deadlocked and by state  | `jvm_threads`           |
| `mc_jvm_gc_collection_seconds` | Time in garbage collection, per collector                             | `jvm_gc`                |
| `mc_player_online`             | Online state per player                                               | `player_online`         |
| `mc_player_statistic`          | Statistics per player                                                 | `player_statistic`      |

### Folia

All metrics run on Folia. Metrics run on the global region scheduler, and villagers are read on their entity schedulers. Two metrics differ:

- `mc_tps` is the TPS of the global region.
- The `mc_tick_duration_*` metrics are `NaN`, because Folia has no API for the tick times of the other regions.

### Player metrics

> [!WARNING]
> Player metrics make a time series for each player that the server has seen. Enable them only on a server with a small number of players.

Enable them in `config.yml`:

```yaml
enable_metrics:
  player_online: true
  player_statistic: true
```

- Player names come from the server's user cache. The plugin does not read player data files on the main thread.
- The statistics of an offline player come from the player's stats file in `<world>/players/stats` (Minecraft 26.1 and later) or `<world>/stats`. The plugin reads a file again when it changes.
- The `statistic` label is the name of a custom statistic in upper case, without `minecraft:`. For example, `minecraft:mob_kills` is `MOB_KILLS`. See the [list of custom statistics](https://minecraft.wiki/w/Statistics#List_of_custom_statistic_names).

## Grafana

The [dashboards](dashboards) folder has sample dashboards. Import one in Grafana, under Dashboards, Import.

- [minecraft-server-dashboard.json](dashboards/minecraft-server-dashboard.json): server, world and JVM metrics.
- [minecraft-players-dashboard.json](dashboards/minecraft-players-dashboard.json): player metrics.
- [minecraft-general-dashboard.json](dashboards/minecraft-general-dashboard.json): a general overview.

## Use the exporter from your own plugin

### Export your own metrics

The exporter includes the Prometheus Java client (client_java 1.x) and serves its default registry. Add `PrometheusExporter` to `depend` in your `plugin.yml`, and add the client as a `provided` dependency:

```xml
<dependency>
    <groupId>io.prometheus</groupId>
    <artifactId>prometheus-metrics-core</artifactId>
    <version>1.10.0</version>
    <scope>provided</scope>
</dependency>
```

Register a metric once, then update it:

```java
private static final Counter COMMAND_USES = Counter.builder()
        .name("mc_my_plugin_command_uses_total")
        .help("Uses of my plugin command")
        .register();

COMMAND_USES.inc();
```

### Add a health check

`/health` answers 200 when every registered health check is healthy, and 503 when one is not.

1. Add the exporter JAR from the [releases](https://github.com/Staticpast/minecraft-prometheus-exporter/releases) to the compile classpath of your plugin.
2. Add `PrometheusExporter` to `depend` in your `plugin.yml`.
3. Implement `de.sldk.mc.health.HealthCheck`:

```java
public class MyHealthCheck implements HealthCheck {
    @Override
    public boolean isHealthy() {
        return true; // Your check
    }
}
```

4. Add it in `onEnable`:

```java
getServer().getServicesManager().load(HealthChecks.class).add(new MyHealthCheck());
```

## Build

```bash
mvn verify
```

The JAR is `target/minecraft-prometheus-exporter-<version>.jar`. [STATICPAST.md](STATICPAST.md) describes how to follow upstream and how to make a release.

## Licence

MIT. See [LICENSE.md](LICENSE.md). The original plugin is by [sladkoff](https://github.com/sladkoff) and its contributors.

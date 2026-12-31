[![](https://img.shields.io/github/v/release/Staticpast/minecraft-prometheus-exporter?style=flat-square)](https://github.com/Staticpast/minecraft-prometheus-exporter/releases/latest)
[![](https://img.shields.io/github/actions/workflow/status/Staticpast/minecraft-prometheus-exporter/test.yml?branch=staticpast&style=flat-square)](https://github.com/Staticpast/minecraft-prometheus-exporter/actions/workflows/test.yml)
[![](https://img.shields.io/github/license/Staticpast/minecraft-prometheus-exporter?style=flat-square)](LICENSE.md)

# Minecraft Prometheus Exporter

A Paper plugin that exports Minecraft server metrics to Prometheus. It also runs on Folia.

This is the Staticpast build of the exporter. Staticpast maintains it for current Minecraft and Java versions, and it runs on the [SuegoFaults](https://suegofaults.com) servers. It started as a fork of [sladkoff/minecraft-prometheus-exporter](https://github.com/sladkoff/minecraft-prometheus-exporter), which has had no release since 3.1.2 (February 2025). [STATICPAST.md](STATICPAST.md) lists each change from upstream.

What this build gives you:

- Paper 26.x on Java 25.
- All metrics on Folia.
- Player names and statistics without file reads on the main thread.
- Statistics of offline players that stay current after a logout.
- The current Prometheus Java client (client_java 1.x) and Jetty 12.1.
- One metric that fails does not fail the scrape.

## Quick start

1. Download `minecraft-prometheus-exporter-<version>-staticpast.jar` from the [latest release](https://github.com/Staticpast/minecraft-prometheus-exporter/releases/latest).
2. Put the JAR in the `plugins` folder of the server.
3. Start the server.

The metrics are at `http://localhost:9940/metrics`. The health check is at `http://localhost:9940/health`.

The first start writes `plugins/PrometheusExporter/config.yml`. Change the host, the port and the metrics there.

## Requirements

| Build                          | Server                           | Java |
|--------------------------------|----------------------------------|------|
| `3.1.2-staticpast.2` and later | Paper or Folia 26.3 and 26.4     | 25   |
| `3.1.2-staticpast.1`           | Bukkit or Paper 1.17.1 and later | 17   |

The first line of each release note gives the newest Minecraft version that the release is tested with, as `Minecraft up to: <version>`.

From `3.1.2-staticpast.2`, the build uses the Paper API. It does not run on Spigot or Bukkit.

## Configuration

```yml
# The HTTP server binds to localhost by default.
# If Prometheus runs on another host or in a container,
# set this to a reachable address, or to 0.0.0.0 for all interfaces.
host: localhost
# Change the port if another program uses it.
port: 9940
# Enable or disable each metric by its config key.
enable_metrics:
  world_size: false
  whitelisted_players: true
```

[Metrics](#metrics) gives the config key and the default of each metric. A metric that is off by default can have a cost on a large server.

### Host and port from the environment

An environment variable or a system property can set the host and the port. The first value that is set wins. A blank value counts as not set.

| Order | Source               | Host                                  | Port                                  |
|-------|----------------------|---------------------------------------|---------------------------------------|
| 1     | Environment variable | `MINECRAFT_PROMETHEUS_EXPORTER_HOST`  | `MINECRAFT_PROMETHEUS_EXPORTER_PORT`  |
| 2     | System property      | `minecraft.prometheus.exporter.host`  | `minecraft.prometheus.exporter.port`  |
| 3     | `config.yml`         | `host`                                | `port`                                |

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

Each server needs its own port.

## Metrics

| Metric                         | Description                                                          | Config key              | Default |
|--------------------------------|----------------------------------------------------------------------|-------------------------|---------|
| `mc_players_total`             | Unique players (online and offline)                                  | `players_total`         | on      |
| `mc_players_online_total`      | Online players per world                                             | `players_online_total`  | on      |
| `mc_whitelisted_players`       | Players on the whitelist                                             | `whitelisted_players`   | off     |
| `mc_loaded_chunks_total`       | Loaded chunks per world                                              | `loaded_chunks_total`   | on      |
| `mc_entities_total`            | Loaded entities per world, type, alive and spawnable                 | `entities_total`        | on      |
| `mc_villagers_total`           | Villagers per world, type, profession and level                      | `villagers_total`       | on      |
| `mc_world_size`                | World size in bytes                                                  | `world_size`            | on      |
| `mc_tps`                       | Ticks per second                                                     | `tps`                   | on      |
| `mc_tick_duration_median`      | Median tick duration in nanoseconds (last 100 ticks)                 | `tick_duration_median`  | on      |
| `mc_tick_duration_average`     | Average tick duration in nanoseconds (last 100 ticks)                | `tick_duration_average` | on      |
| `mc_tick_duration_min`         | Shortest tick duration in nanoseconds (last 100 ticks)               | `tick_duration_min`     | off     |
| `mc_tick_duration_max`         | Longest tick duration in nanoseconds (last 100 ticks)                | `tick_duration_max`     | on      |
| `mc_jvm_memory`                | JVM memory: `max`, `free` and `allocated`                            | `jvm_memory`            | on      |
| `mc_jvm_threads_*`             | JVM threads: current, daemon, peak, started, deadlocked and by state | `jvm_threads`           | on      |
| `mc_jvm_gc_collection_seconds` | Time in garbage collection, per collector                            | `jvm_gc`                | on      |
| `mc_player_online`             | Online state per player                                              | `player_online`         | off     |
| `mc_player_statistic`          | Statistics per player                                                | `player_statistic`      | off     |

`last 100 ticks` applies to Paper. [Folia](#folia) uses a time interval.

### Folia

All metrics run on Folia. Metrics run on the global region scheduler, and villagers are read on their entity schedulers. These metrics differ:

- `mc_tps` is the mean TPS of all regions over the last 15 seconds. When no region is loaded, it is the TPS of the global region.
- The `mc_tick_duration_*` metrics use the ticks of all regions over the last 5 seconds. When no region is loaded, they are `NaN`. A tick that is still running counts with its duration so far.

One slow region has a small effect on the mean TPS when there are many regions. `mc_tick_duration_max` shows it.

Folia has no API that lists the regions, so the exporter reads Folia's internals. If a Folia update changes them, the server log has one warning, `mc_tps` is the TPS of the global region and `mc_tick_duration_*` are `NaN`.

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
    <version>…</version>
    <scope>provided</scope>
</dependency>
```

Use the `prometheus-client.version` from the `pom.xml` of the release that you run. Register a metric once, then update it:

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

## Bug reports

Report a problem with this build in the [issues of this repository](https://github.com/Staticpast/minecraft-prometheus-exporter/issues). Do not report it to upstream. Give the release, the server version, and the part of the server log that shows the problem.

## Build

```bash
mvn verify
```

The JAR is `target/minecraft-prometheus-exporter-<version>.jar`. [STATICPAST.md](STATICPAST.md) describes how to follow upstream and how to make a release.

## Licence

MIT. See [LICENSE.md](LICENSE.md). The original plugin is by [sladkoff](https://github.com/sladkoff) and its contributors.

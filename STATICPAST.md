# Staticpast build of minecraft-prometheus-exporter

This fork builds the exporter for the SuegoFaults Minecraft server (https://suegofaults.com). The `staticpast` branch is an upstream release tag plus the patches below.

## Patches on top of the upstream tag

- `jetty.version` 12.0.16 -> 12.1.16. 12.0.16 has open advisories: CVE-2026-2332, CVE-2025-11143, CVE-2026-8384, CVE-2026-6790, CVE-2026-10051 and CVE-2026-1605.
- `json-path.version` 2.9.0 -> 3.0.0. json-path 2.9.0 brings json-smart 2.5.0, which has CVE-2024-57699. json-path 3.0.0 brings json-smart 2.6.0.
- Test dependencies: JUnit 5.11.4 -> 6.1.3, Mockito 5.15.2 -> 5.25.0, AssertJ 3.27.3 -> 3.27.7, REST Assured 5.5.0 -> 7.0.0. The Byte Buddy in Mockito 5.15.2 does not support Java 25, and SuegoFaults builds on Java 25. Tests only: the jar does not change.
- Maven plugins: compiler 3.13.0 -> 3.16.0, surefire 3.5.2 -> 3.6.1, assembly 3.7.1 -> 3.8.0.
- `CompressionHandler` with `GzipCompression` in place of `GzipHandler`, which Jetty 12.1 marks for removal.
- `paper-api.version` 1.20.4 -> 26.4, Java release 17 -> 25, Kotlin 2.1.10 -> 2.5.0. SuegoFaults runs Paper 26.x on Java 25, and the build then finds API changes. The jar needs Java 25. Villager types and professions are registry values in 26.3, so the tests get empty registries from `EmptyRegistryAccess`.
- Upstream PR #319, cherry-picked: the tick duration metrics report NaN before the first tick, not `/ by zero` (upstream issue #310).
- Upstream PR #292, cherry-picked: environment variables and system properties can set the host and the port. Upstream merged it after the 3.1.2 tag.
- The host and port overrides are in `OverridablePluginConfig`, not in `PrometheusExporter`. A blank value counts as not set, and the error for an invalid port names its source. This replaces the code of upstream PR #292.
- Player names come from the user cache, and each name is read once. For an offline player, `getName()` reads the player data file on the main thread, and a scrape then stalls the server (upstream issue #314).
- The stats of an offline player come from the player's stats file, and the file is read again when it changes. Before, all files were read once, so stats did not change after logout until a restart (upstream issue #248).
- The stats files of offline players come from `<world>/players/stats`, where Minecraft 26.1 and later keep them, with `<world>/stats` as the fallback. Before, `mc_player_statistic` had no values for offline players on 26.x.
- Folia support for all metrics (upstream issues #232, #233 and #234). Metrics run on the global region scheduler, which is the main thread on Paper, and villagers are read on their entity schedulers. One failing metric no longer fails the scrape.
- On Folia, `mc_tps` and the `mc_tick_duration_*` metrics cover all regions. The idea is from upstream PR #316, but the code is new: it pools the tick times of the regions, and it does not report 20 TPS or 50 ms when a read fails.
- Prometheus Java client 0.16.0 (`simpleclient`, end of life) -> client_java 1.10.0 (`prometheus-metrics-core`, `prometheus-metrics-instrumentation-jvm`, `prometheus-metrics-exposition-textformats`). The `mc_*` metric names, label names and types do not change. In the text output, label names are sorted and a label list has no trailing comma. The JVM metrics read from a private registry and get the `mc_` prefix. A JVM that refuses a value (Azul, upstream issue #197) no longer fails the scrape: the metric group is empty. `MetricsOutputTest` checks the names and types of all metrics.
- `README.md` describes this build: Paper and Folia 26.x on Java 25, the Staticpast releases, the metrics and config keys of this build, and client_java 1.x for other plugins. `plugin.yml` names Staticpast as an author and links to this repository.
- No `.github/FUNDING.yml`, `.github/stale.yml`, `.github/workflows/release.yml` or `.github/ISSUE_TEMPLATE`. They are for the upstream project: its sponsor links, a stale bot that no longer runs, its release flow and its issue forms.
- `.github/workflows/test.yml` runs on the `staticpast` branch with Temurin 25. Each action is pinned to a commit SHA, the token can only read, and the checkout keeps no credentials.
- `.github/dependabot.yml` opens weekly pull requests for the GitHub Actions SHAs and the Maven dependencies.
- `docker-compose.yml` starts Paper 26.3 on the `itzg/minecraft-server` 2026.12.0 Java 25 image, not Folia 1.20.4.

Keep one commit per patch. Then a rebase drops a patch that upstream already has, or you drop its commit.

The plugin version stays the upstream release number.

## Follow upstream

```bash
git fetch upstream --tags
git rebase --onto <new upstream tag> <old upstream tag> staticpast
# Re-check each patch: drop it when upstream already has the fix.
```

## Build and release

```bash
mvn -q package
cp target/minecraft-prometheus-exporter-<version>.jar minecraft-prometheus-exporter-<version>-staticpast.jar
gh release create v<version>-staticpast.<n> minecraft-prometheus-exporter-<version>-staticpast.jar \
  --target staticpast --title "<title>" --notes "Minecraft up to: <version>"
```

The first line of the release notes must be `Minecraft up to: <version>`. SuegoFaults reads it to know which Minecraft versions a release supports. The exporter does not check the Minecraft version, so use the newest version that SuegoFaults runs or tests. The asset name ends in `-staticpast.jar`.

SuegoFaults pulls the release asset with `mise run plugins:third-party` (`minecraft-config/third-party.toml`).

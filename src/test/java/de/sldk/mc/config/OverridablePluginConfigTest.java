package de.sldk.mc.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OverridablePluginConfigTest {

    private static final String PORT_VARIABLE = "MINECRAFT_PROMETHEUS_EXPORTER_PORT";
    private static final String PORT_PROPERTY = "minecraft.prometheus.exporter.port";

    private final YamlConfiguration file = new YamlConfiguration();

    @BeforeEach
    void setUp() {
        file.set("host", "file.example");
        file.set("port", 1);
    }

    @Test
    void the_environment_variable_wins() {
        assertThat(port(Map.of(PORT_VARIABLE, "3"), Map.of(PORT_PROPERTY, "2"))).isEqualTo(3);
    }

    @Test
    void the_system_property_wins_over_the_file() {
        assertThat(port(Map.of(), Map.of(PORT_PROPERTY, "2"))).isEqualTo(2);
    }

    @Test
    void the_file_is_used_when_there_is_no_override() {
        assertThat(port(Map.of(), Map.of())).isEqualTo(1);
    }

    @Test
    void a_blank_value_counts_as_not_set() {
        assertThat(port(Map.of(PORT_VARIABLE, ""), Map.of(PORT_PROPERTY, " "))).isEqualTo(1);
    }

    @Test
    void an_invalid_port_names_its_source() {
        assertThatThrownBy(() -> port(Map.of(PORT_VARIABLE, "abc"), Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(PORT_VARIABLE + " is not valid: \"abc\"");
        assertThatThrownBy(() -> port(Map.of(), Map.of(PORT_PROPERTY, "65536")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(PORT_PROPERTY + " is not valid: \"65536\"");
    }

    @Test
    void the_host_has_its_own_variable() {
        Map<String, String> environment = Map.of("MINECRAFT_PROMETHEUS_EXPORTER_HOST", "0.0.0.0");

        assertThat(PrometheusExporterConfig.HOST.get(file, environment::get, name -> null)).isEqualTo("0.0.0.0");
    }

    private Integer port(Map<String, String> environment, Map<String, String> properties) {
        return PrometheusExporterConfig.PORT.get(file, environment::get, properties::get);
    }
}

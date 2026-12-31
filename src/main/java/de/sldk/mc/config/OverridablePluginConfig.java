package de.sldk.mc.config;

import java.util.Locale;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * A config value that an environment variable or a system property can override, in that order. A blank value counts
 * as not set.
 */
public class OverridablePluginConfig<T> extends PluginConfig<T> {

    private final String environmentVariable;
    private final String systemProperty;
    private final Function<String, T> parser;

    protected OverridablePluginConfig(String key, T defaultValue, Function<String, T> parser) {
        super(key, defaultValue);
        this.environmentVariable = "MINECRAFT_PROMETHEUS_EXPORTER_" + key.toUpperCase(Locale.ROOT);
        this.systemProperty = "minecraft.prometheus.exporter." + key;
        this.parser = parser;
    }

    /**
     * @throws IllegalArgumentException when the override is not valid. The message names its source.
     */
    @Override
    public T get(FileConfiguration config) {
        return get(config, System::getenv, System::getProperty);
    }

    T get(FileConfiguration config, UnaryOperator<String> environment, UnaryOperator<String> properties) {
        String value = environment.apply(environmentVariable);
        if (isSet(value)) {
            return parse(environmentVariable, value);
        }
        value = properties.apply(systemProperty);
        if (isSet(value)) {
            return parse(systemProperty, value);
        }
        return super.get(config);
    }

    private static boolean isSet(String value) {
        return value != null && !value.isBlank();
    }

    private T parse(String source, String value) {
        try {
            return parser.apply(value.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(source + " is not valid: \"" + value + "\"", e);
        }
    }
}

package com.watchit.config;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Immutable application configuration resolved from system properties, environment variables, or defaults.
 */
public record AppConfig(Path dataDirectory) {

    public AppConfig {
        Objects.requireNonNull(dataDirectory, "Data directory must not be null");
    }

    public static AppConfig loadDefault() {
        String prop = System.getProperty("watchit.data.dir");
        if (prop != null && !prop.isBlank()) {
            return new AppConfig(Path.of(prop.trim()));
        }
        String env = System.getenv("WATCHIT_DATA_DIR");
        if (env != null && !env.isBlank()) {
            return new AppConfig(Path.of(env.trim()));
        }
        return new AppConfig(Path.of("data"));
    }
}

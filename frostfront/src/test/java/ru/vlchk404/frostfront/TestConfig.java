package ru.vlchk404.frostfront;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Loads the real config.yml from main resources so tests check the shipped defaults. */
final class TestConfig {
    private TestConfig() {}

    static Config load() {
        String path = System.getProperty("frostfront.config", "src/main/resources/config.yml");
        File f = new File(path);
        if (!f.exists()) f = new File("frostfront/" + path);
        if (!f.exists()) throw new IllegalStateException("config.yml not found: " + path);
        try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            return new Config(YamlConfiguration.loadConfiguration(r));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

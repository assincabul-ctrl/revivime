package com.revivemereplica.util;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Plugin asli menyimpan walk-speed asli pemain ke file cache YAML terpisah
 * supaya kalau server crash/di-force-stop saat seorang pemain masih berstatus
 * "down", walk speed-nya tetap bisa dikembalikan saat dia join lagi — walau
 * status "down" itu sendiri tidak didesain bertahan lintas-restart (lihat
 * docs/01-ANALISIS-PLUGIN-ASLI.md bagian 3.8). Kelas ini adalah padanannya.
 */
public final class WalkSpeedCache {

    private final Plugin plugin;
    private final File file;
    private final YamlConfiguration yaml;

    public WalkSpeedCache(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "antiCrashBugs_Cache.yml");
        this.yaml = YamlConfiguration.loadConfiguration(file);
    }

    public void store(UUID playerId, double originalWalkSpeed) {
        yaml.set(playerId.toString(), originalWalkSpeed);
        save();
    }

    public void clear(UUID playerId) {
        if (yaml.contains(playerId.toString())) {
            yaml.set(playerId.toString(), null);
            save();
        }
    }

    /** Kembalikan walk speed tersimpan untuk pemain ini, atau null kalau tidak ada entri. */
    public Double take(UUID playerId) {
        String key = playerId.toString();
        if (!yaml.contains(key)) {
            return null;
        }
        double value = yaml.getDouble(key);
        yaml.set(key, null);
        save();
        return value;
    }

    private void save() {
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Gagal menyimpan antiCrashBugs_Cache.yml", exception);
        }
    }
}

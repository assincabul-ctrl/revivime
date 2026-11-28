package com.revivemereplica;

import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.logging.Level;

/**
 * Wrapper bertipe di atas {@code config.yml} supaya seluruh kelas lain tidak
 * perlu mengetik ulang string key config (rawan typo) dan supaya nilai
 * langsung ikut berubah begitu {@link #reload()} dipanggil lewat
 * {@code /reviveme reload}.
 */
public final class ReviveConfig {

    private final Plugin plugin;
    private FileConfiguration cfg;

    public ReviveConfig(Plugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        plugin.reloadConfig();
        this.cfg = plugin.getConfig();
    }

    public FileConfiguration raw() {
        return cfg;
    }

    // --- Totem & flow utama ---
    public boolean totemFirst() {
        return cfg.getBoolean("totem-first", false);
    }

    public boolean potionEnable() {
        return cfg.getBoolean("potion.enable", false);
    }

    public String potionEffectName() {
        return cfg.getString("potion.effect", "BLINDNESS");
    }

    public int potionLevel() {
        return cfg.getInt("potion.level", 1);
    }

    public boolean enableForceDeath() {
        return cfg.getBoolean("EnableForceDeath", true);
    }

    public double relivedHealth() {
        return cfg.getDouble("relivedHealth", 0.5);
    }

    public int relivingTimeSeconds() {
        return cfg.getInt("relivingTime", 10);
    }

    public boolean itemSteal() {
        return cfg.getBoolean("itemSteal", false);
    }

    // --- World ---
    public boolean disableWorldsEnable() {
        return cfg.getBoolean("disbleWorldsEnable", true);
    }

    public boolean enableWorldsEnable() {
        return cfg.getBoolean("enableWorldsEnable", false);
    }

    public List<String> disableWorlds() {
        return cfg.getStringList("disableWorlds");
    }

    public List<String> enableWorlds() {
        return cfg.getStringList("enableWorlds");
    }

    // --- Timer ---
    public int deathDelaySeconds() {
        return cfg.getInt("delays.deathDelay", 90);
    }

    public int invulnerabilityDelaySeconds() {
        return cfg.getInt("delays.invulnerabilityDelay", 30);
    }

    // --- HUD ---
    public boolean hudScoreboard() {
        return cfg.getBoolean("info.scoreboard", true);
    }

    public boolean hudTitle() {
        return cfg.getBoolean("info.title", false);
    }

    public String titleTitle() {
        return cfg.getString("title.title", "");
    }

    public String titleSubtitle() {
        return cfg.getString("title.subTitle", "");
    }

    public String scoreboardLine(String key, String fallback) {
        return cfg.getString("scoreboard." + key, fallback);
    }

    public double walkSpeedWhileDown() {
        return cfg.getDouble("playersConfig.speed", 0.04);
    }

    // --- Pesan ---
    public String message(String path) {
        String value = cfg.getString("messages." + path);
        return value != null ? value : "";
    }

    public String messagePrefix() {
        return cfg.getString("messages.prefix", "");
    }

    // --- Permission gates ---
    public boolean revivePlayerEnablePermission() {
        return cfg.getBoolean("permissions.revivePlayerEnablePermission", false);
    }

    public boolean reviveVictimEnablePermission() {
        return cfg.getBoolean("permissions.reviveVictimEnablePermission", false);
    }

    public boolean itemStealPlayerPermission() {
        return cfg.getBoolean("permissions.itemStealPlayer", false);
    }

    public boolean itemStealVictimPermission() {
        return cfg.getBoolean("permissions.itemStealVictim", false);
    }

    // --- Suara ---
    public int relivingNoteIndex() {
        return cfg.getInt("sounds.reliving", 1);
    }

    public Sound noPermissionSound() {
        return parseSound(cfg.getString("sounds.noPermission", "ENTITY_VILLAGER_NO"), Sound.ENTITY_VILLAGER_NO);
    }

    public Sound revivedSuccessfullySound() {
        return parseSound(cfg.getString("sounds.revivedSuccessfully", "ENTITY_MAGMA_CUBE_JUMP"), Sound.ENTITY_MAGMA_CUBE_JUMP);
    }

    private Sound parseSound(String raw, Sound fallback) {
        if (raw == null) {
            return fallback;
        }
        try {
            return Sound.valueOf(raw);
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().log(Level.WARNING, "Nama Sound tidak dikenal di config: " + raw + ", memakai default.");
            return fallback;
        }
    }

    // --- Soft-depend ---
    public boolean citizensCompatEnable() {
        return cfg.getBoolean("CitizensCompatibility.enable", false);
    }

    public boolean citizensDamagedNpc() {
        return cfg.getBoolean("CitizensCompatibility.damagedNpc", false);
    }

    public boolean crackShotCompatEnable() {
        return cfg.getBoolean("CrackShotCompatibility.enable", false);
    }

    public boolean crackShotUseWeaponIfDamaged() {
        return cfg.getBoolean("CrackShotCompatibility.useWeaponIfDamaged", false);
    }

    public boolean qualityArmoryCompatEnable() {
        return cfg.getBoolean("QualityArmoryCompatibility.enable", false);
    }

    public boolean qualityArmoryUseWeaponIfDamaged() {
        return cfg.getBoolean("QualityArmoryCompatibility.useWeaponIfDamaged", false);
    }

    // --- Update checker / promo (dipertahankan sesuai keputusan Anda) ---
    public boolean legacyUpdateAndPromoEnable() {
        return cfg.getBoolean("legacyUpdateAndPromoMessage.enable", true);
    }

    public int legacySpigotResourceId() {
        return cfg.getInt("legacyUpdateAndPromoMessage.spigotResourceId", 78184);
    }

    public int legacyPromoDelaySeconds() {
        return cfg.getInt("legacyUpdateAndPromoMessage.delaySeconds", 10);
    }

    public List<String> commandsBlacklist() {
        return cfg.getStringList("commands-blacklist");
    }
}

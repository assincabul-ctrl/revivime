package com.revivemereplica;

import com.revivemereplica.integration.CrackShotIntegration;
import com.revivemereplica.integration.QualityArmoryIntegration;
import com.revivemereplica.nms.PoseBroadcaster;
import com.revivemereplica.util.ScoreHud;
import com.revivemereplica.util.UpdateChecker;
import com.revivemereplica.util.WalkSpeedCache;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class ReviveMeReplicaPlugin extends JavaPlugin implements Listener {

    private ReviveConfig config;
    private ReviveManager manager;
    private UpdateChecker updateChecker;
    private String latestKnownVersion;
    private boolean legacyPromoDisabledForSession;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.config = new ReviveConfig(this);

        PoseBroadcaster poseBroadcaster = new PoseBroadcaster(this);
        ScoreHud scoreHud = new ScoreHud(Bukkit.getScoreboardManager());
        WalkSpeedCache walkSpeedCache = new WalkSpeedCache(this);

        this.manager = new ReviveManager(this, config, poseBroadcaster, scoreHud, walkSpeedCache);
        manager.start();
        ReviveApi.bind(manager);

        getServer().getPluginManager().registerEvents(new EventsListener(manager, config, walkSpeedCache), this);
        getServer().getPluginManager().registerEvents(this, this);

        var executor = new Commands(this, manager, config);
        var command = getCommand("reviveme");
        if (command != null) {
            command.setExecutor(executor);
            command.setTabCompleter(new AutoComplete());
        }

        registerSoftDepends();

        if (config.legacyUpdateAndPromoEnable()) {
            this.updateChecker = new UpdateChecker(this, config.legacySpigotResourceId());
            updateChecker.fetchLatestVersion(version -> this.latestKnownVersion = version);
        }

        getLogger().info("ReviveMeReplica aktif untuk Paper 1.21.1 (replika independen ReviveMe v0.4.4).");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.shutdown();
        }
    }

    private void registerSoftDepends() {
        if (config.crackShotCompatEnable() && CrackShotIntegration.isInstalled()) {
            new CrackShotIntegration(this).register();
        }
        if (config.qualityArmoryCompatEnable() && QualityArmoryIntegration.isInstalled()) {
            new QualityArmoryIntegration(this).register();
        }
    }

    public void disableLegacyPromoForSession() {
        this.legacyPromoDisabledForSession = true;
    }

    // Dipertahankan sesuai keputusan Anda: notifikasi update & promo ke OP,
    // persis seperti perilaku plugin asli (lihat util/UpdateChecker.java).
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!player.isOp() || !config.legacyUpdateAndPromoEnable() || legacyPromoDisabledForSession) {
            return;
        }
        int delayTicks = Math.max(0, config.legacyPromoDelaySeconds()) * 20;
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!player.isOnline() || legacyPromoDisabledForSession) {
                return;
            }
            String current = getPluginMeta().getVersion();
            if (latestKnownVersion != null && !latestKnownVersion.equalsIgnoreCase(current)) {
                player.sendMessage(Component.text(
                        "[ReviveMeReplica] Versi baru resource ReviveMe (" + latestKnownVersion
                                + ") terdeteksi di SpigotMC - ini cek terhadap halaman ReviveMe ASLI "
                                + "(bukan halaman replika ini): https://www.spigotmc.org/resources/"
                                + config.legacySpigotResourceId() + "/"));
            }
            player.sendMessage(Component.text(
                    "[ReviveMeReplica] Ketik /reviveme mdisable untuk mematikan notifikasi ini."));
        }, delayTicks);
    }
}

package com.revivemereplica;

import com.revivemereplica.model.DownedPlayer;
import com.revivemereplica.model.ReviveSession;
import com.revivemereplica.nms.PoseBroadcaster;
import com.revivemereplica.util.Msg;
import com.revivemereplica.util.NearbyPlayers;
import com.revivemereplica.util.ScoreHud;
import com.revivemereplica.util.WalkSpeedCache;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * State machine utama. Padanan dari ReviveManager.java plugin asli, lihat
 * docs/01-ANALISIS-PLUGIN-ASLI.md bagian 3 untuk spesifikasi perilaku lengkap
 * yang diikuti kelas ini.
 *
 * <p>Berbeda dari plugin asli (field statis tersebar), seluruh state di sini
 * dipegang sebagai instance field supaya tidak bocor antar-reload plugin dan
 * lebih mudah diuji.
 *
 * <p>Catatan performa: hanya ADA SATU scheduled task (1 tick) untuk seluruh
 * server, bukan satu task per pemain down, sesuai mandat optimasi performa.
 */
public final class ReviveManager {

    private final Plugin plugin;
    private final ReviveConfig config;
    private final PoseBroadcaster poseBroadcaster;
    private final ScoreHud scoreHud;
    private final WalkSpeedCache walkSpeedCache;

    private final Map<UUID, DownedPlayer> downed = new HashMap<>();
    private final Map<UUID, ReviveSession> reviveByVictim = new HashMap<>();
    private final Set<UUID> forcingRealDeath = new HashSet<>();
    private final Set<UUID> debugEnabled = new HashSet<>();

    private BukkitTask globalTask;
    private int tickCounter;

    public ReviveManager(Plugin plugin, ReviveConfig config, PoseBroadcaster poseBroadcaster,
                         ScoreHud scoreHud, WalkSpeedCache walkSpeedCache) {
        this.plugin = plugin;
        this.config = config;
        this.poseBroadcaster = poseBroadcaster;
        this.scoreHud = scoreHud;
        this.walkSpeedCache = walkSpeedCache;
    }

    public void start() {
        this.globalTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void shutdown() {
        if (globalTask != null) {
            globalTask.cancel();
        }
        // Sama seperti onDisable() plugin asli: jangan biarkan ada pemain nyangkut di status down.
        for (UUID id : new ArrayList<>(downed.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                endDown(player, EndReason.PLUGIN_DISABLED);
            }
        }
    }

    // ------------------------------------------------------------------
    // World enable/disable
    // ------------------------------------------------------------------

    public boolean isWorldEnabled(World world) {
        String name = world.getName();
        if (config.enableWorldsEnable()) {
            return config.enableWorlds().contains(name);
        }
        if (config.disableWorldsEnable()) {
            return !config.disableWorlds().contains(name);
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Query
    // ------------------------------------------------------------------

    public boolean isDown(UUID id) {
        return downed.containsKey(id);
    }

    public DownedPlayer downedPlayer(UUID id) {
        return downed.get(id);
    }

    public boolean isForcingRealDeath(UUID id) {
        return forcingRealDeath.contains(id);
    }

    public boolean isReviving(UUID reviverId) {
        return reviveByVictim.values().stream().anyMatch(s -> s.reviverId().equals(reviverId));
    }

    /** Sesi revive di mana pemain ini berperan sebagai penolong, atau null kalau tidak ada. */
    public ReviveSession reviveSessionByReviver(UUID reviverId) {
        return reviveByVictim.values().stream().filter(s -> s.reviverId().equals(reviverId)).findFirst().orElse(null);
    }

    public ReviveSession reviveSessionFor(UUID victimId) {
        return reviveByVictim.get(victimId);
    }

    public boolean toggleDebug(UUID id) {
        if (debugEnabled.remove(id)) {
            return false;
        }
        debugEnabled.add(id);
        return true;
    }

    /** Padanan mode debug plugin asli: broadcast log transisi state ke pemain yang mengaktifkannya. */
    private void debugLog(String message) {
        if (debugEnabled.isEmpty()) {
            return;
        }
        Component line = Component.text("[debug] " + message, net.kyori.adventure.text.format.NamedTextColor.GRAY);
        for (UUID id : debugEnabled) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.sendMessage(line);
            }
        }
    }

    // ------------------------------------------------------------------
    // Masuk status down
    // ------------------------------------------------------------------

    public void startDown(Player victim, EntityDamageEvent cause) {
        if (isDown(victim.getUniqueId())) {
            return;
        }
        DownedPlayer dp = new DownedPlayer(
                victim.getUniqueId(),
                victim.getGameMode(),
                victim.getWalkSpeed(),
                cause,
                config.deathDelaySeconds(),
                config.invulnerabilityDelaySeconds()
        );
        downed.put(victim.getUniqueId(), dp);
        walkSpeedCache.store(victim.getUniqueId(), victim.getWalkSpeed());

        victim.setGameMode(GameMode.ADVENTURE);
        victim.setWalkSpeed((float) config.walkSpeedWhileDown());
        victim.setSwimming(true);
        victim.setSprinting(false);
        victim.setGliding(false);
        if (victim.getVehicle() != null) {
            victim.leaveVehicle();
        }
        if (config.potionEnable()) {
            applyConfiguredPotion(victim);
        }

        refreshBarrier(victim, dp);
        for (Player viewer : NearbyPlayers.around(victim, NearbyPlayers.POSE_BROADCAST_RADIUS)) {
            poseBroadcaster.broadcastSwimmingPose(victim, viewer);
        }

        victim.sendMessage(prefixed(config.message("shotDown.korban")));
        if (cause instanceof org.bukkit.event.entity.EntityDamageByEntityEvent byEntity
                && byEntity.getDamager() instanceof Player attacker) {
            attacker.sendMessage(prefixed(Msg.parse(config.message("shotDown.penyerang"),
                    Msg.placeholder("VICTIM", victim.getName()), Msg.hudPalette(config.raw()))));
        }

        refreshHud(victim, dp);
        debugLog(victim.getName() + " masuk status DOWN (deathDelay=" + config.deathDelaySeconds()
                + "s, invulnerability=" + config.invulnerabilityDelaySeconds() + "s)");
    }

    private void applyConfiguredPotion(Player victim) {
        try {
            org.bukkit.potion.PotionEffectType type = org.bukkit.potion.PotionEffectType.getByName(config.potionEffectName());
            if (type != null) {
                victim.addPotionEffect(new org.bukkit.potion.PotionEffect(type, Integer.MAX_VALUE, Math.max(0, config.potionLevel() - 1)));
            }
        } catch (Exception ignored) {
            // Nama potion effect tidak valid di config - abaikan, jangan sampai menjatuhkan seluruh alur down.
        }
    }

    // ------------------------------------------------------------------
    // Keluar status down (revive sukses, force death, atau dibersihkan paksa)
    // ------------------------------------------------------------------

    public enum EndReason {REVIVED, TOTEM_SAVED, DIED, DISABLED_WORLD, PLUGIN_DISABLED, DISCONNECTED}

    public void endDown(Player victim, EndReason reason) {
        DownedPlayer dp = downed.remove(victim.getUniqueId());
        if (dp == null) {
            return;
        }
        debugLog(victim.getName() + " keluar status DOWN (alasan: " + reason + ")");
        cancelReviveSession(victim.getUniqueId(), reason != EndReason.REVIVED);

        if (victim.isOnline()) {
            victim.setGameMode(dp.previousGameMode());
            victim.setWalkSpeed((float) dp.previousWalkSpeed());
            victim.setSwimming(false);
            scoreHud.clear(victim);
            if (config.hudTitle()) {
                victim.resetTitle();
            }
            restoreBarrier(victim, dp);
            for (Player viewer : NearbyPlayers.around(victim, NearbyPlayers.POSE_BROADCAST_RADIUS)) {
                poseBroadcaster.broadcastStandingPose(victim, viewer);
            }
        }
        walkSpeedCache.clear(victim.getUniqueId());
    }

    // ------------------------------------------------------------------
    // Force death
    // ------------------------------------------------------------------

    public void forceDeath(Player victim) {
        UUID id = victim.getUniqueId();
        if (!isDown(id)) {
            return;
        }
        forcingRealDeath.add(id);
        try {
            // Memakai pipeline damage() publik Bukkit (bukan setHealth(0) langsung) supaya
            // Totem of Undying asli di tangan korban tetap berfungsi persis seperti vanilla
            // (termasuk memicu EntityResurrectEvent), tanpa kita perlu menulis ulang logika
            // totem secara manual seperti pendekatan plugin asli.
            victim.damage(1000.0D);
        } finally {
            forcingRealDeath.remove(id);
        }

        if (victim.isOnline() && victim.getHealth() > 0) {
            victim.sendMessage(prefixed(config.message("forceDeath.korban")));
            endDown(victim, EndReason.TOTEM_SAVED);
        } else {
            endDown(victim, EndReason.DIED);
        }
    }

    // ------------------------------------------------------------------
    // Barrier block client-side di atas kepala
    // ------------------------------------------------------------------

    private void refreshBarrier(Player victim, DownedPlayer dp) {
        Location above = victim.getLocation().add(0, 2, 0).getBlock().getLocation();
        if (dp.currentBarrierBlock() != null && !dp.currentBarrierBlock().equals(above)) {
            restoreBarrier(victim, dp);
        }
        BlockData barrier = org.bukkit.Material.BARRIER.createBlockData();
        victim.sendBlockChange(above, barrier);
        dp.setCurrentBarrierBlock(above);
    }

    private void restoreBarrier(Player victim, DownedPlayer dp) {
        Location loc = dp.currentBarrierBlock();
        if (loc != null && loc.getWorld() != null) {
            victim.sendBlockChange(loc, loc.getBlock().getBlockData());
        }
        dp.setCurrentBarrierBlock(null);
    }

    // ------------------------------------------------------------------
    // Revive
    // ------------------------------------------------------------------

    public static final double REVIVE_RANGE_BLOCKS = 1.0;

    public void startRevive(Player reviver, Player victim) {
        if (!isDown(victim.getUniqueId()) || isReviving(reviver.getUniqueId())
                || reviveByVictim.containsKey(victim.getUniqueId())) {
            return;
        }
        ReviveSession session = new ReviveSession(reviver.getUniqueId(), victim.getUniqueId(), config.relivingTimeSeconds());
        reviveByVictim.put(victim.getUniqueId(), session);
        downed.get(victim.getUniqueId()).setCurrentReviverId(reviver.getUniqueId());

        reviver.sendMessage(prefixed(Msg.parse(config.message("startReliving.penolong"),
                Msg.placeholder("VICTIM", victim.getName()), Msg.hudPalette(config.raw()))));
        victim.sendMessage(prefixed(Msg.parse(config.message("startReliving.korban"),
                Msg.placeholder("PLAYER", reviver.getName()), Msg.hudPalette(config.raw()))));
        debugLog(reviver.getName() + " mulai me-revive " + victim.getName()
                + " (butuh " + config.relivingTimeSeconds() + "s)");
    }

    public void cancelRevive(UUID victimId) {
        cancelReviveSession(victimId, true);
    }

    private void cancelReviveSession(UUID victimId, boolean notify) {
        ReviveSession session = reviveByVictim.remove(victimId);
        if (session == null) {
            return;
        }
        DownedPlayer dp = downed.get(victimId);
        if (dp != null) {
            dp.setCurrentReviverId(null);
        }
        if (notify) {
            Player reviver = Bukkit.getPlayer(session.reviverId());
            Player victim = Bukkit.getPlayer(victimId);
            if (reviver != null) {
                reviver.sendMessage(prefixed(config.message("cancelReliving.penolong")));
            }
            if (victim != null) {
                victim.sendMessage(prefixed(config.message("cancelReliving.korban")));
            }
        }
    }

    /** Dipanggil dari EventsListener saat salah satu partisipan bergerak/pindah world. */
    public void validateReviveDistance(UUID possibleParticipantId) {
        for (ReviveSession session : new ArrayList<>(reviveByVictim.values())) {
            if (!session.reviverId().equals(possibleParticipantId) && !session.victimId().equals(possibleParticipantId)) {
                continue;
            }
            Player reviver = Bukkit.getPlayer(session.reviverId());
            Player victim = Bukkit.getPlayer(session.victimId());
            if (reviver == null || victim == null
                    || !reviver.getWorld().equals(victim.getWorld())
                    || reviver.getLocation().distance(victim.getLocation()) > REVIVE_RANGE_BLOCKS) {
                cancelReviveSession(session.victimId(), true);
            }
        }
    }

    private void completeRevive(ReviveSession session) {
        Player victim = Bukkit.getPlayer(session.victimId());
        Player reviver = Bukkit.getPlayer(session.reviverId());
        reviveByVictim.remove(session.victimId());
        if (victim == null) {
            return;
        }
        victim.setHealth(Math.min(config.relivedHealth(), victim.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue()));
        victim.sendMessage(prefixed(Msg.parse(config.message("revivedSuccessfully.korban"),
                Msg.placeholder("PLAYER", reviver != null ? reviver.getName() : "?"), Msg.hudPalette(config.raw()))));
        victim.playSound(victim.getLocation(), config.revivedSuccessfullySound(), 1f, 1f);
        if (reviver != null) {
            reviver.sendMessage(prefixed(Msg.parse(config.message("revivedSuccessfully.penolong"),
                    Msg.placeholder("VICTIM", victim.getName()), Msg.hudPalette(config.raw()))));
        }
        debugLog(victim.getName() + " berhasil direvive oleh "
                + (reviver != null ? reviver.getName() : "?"));
        endDown(victim, EndReason.REVIVED);
    }

    // ------------------------------------------------------------------
    // Loop utama (1 tick, satu-satunya scheduled task plugin ini)
    // ------------------------------------------------------------------

    private void tick() {
        tickCounter++;
        boolean secondBoundary = tickCounter % 20 == 0;

        for (DownedPlayer dp : new ArrayList<>(downed.values())) {
            Player victim = Bukkit.getPlayer(dp.victimId());
            if (victim == null || !victim.isOnline()) {
                continue; // dibersihkan oleh PlayerQuitEvent, bukan di sini
            }
            victim.setSwimming(true);
            victim.setSprinting(false);
            refreshBarrier(victim, dp);
            for (Player viewer : NearbyPlayers.around(victim, NearbyPlayers.POSE_BROADCAST_RADIUS)) {
                poseBroadcaster.broadcastSwimmingPose(victim, viewer);
            }

            if (secondBoundary) {
                dp.decrementInvulnerabilityTime();
                dp.decrementDeathTime();
                refreshHud(victim, dp);
                if (dp.deathTimeRemaining() <= 0) {
                    forceDeath(victim);
                    continue;
                }
            }
        }

        if (secondBoundary) {
            for (ReviveSession session : new ArrayList<>(reviveByVictim.values())) {
                Player victim = Bukkit.getPlayer(session.victimId());
                Player reviver = Bukkit.getPlayer(session.reviverId());
                if (victim == null || reviver == null) {
                    cancelReviveSession(session.victimId(), false);
                    continue;
                }
                session.tick();
                victim.getWorld().spawnParticle(Particle.HEART, victim.getLocation().add(0, 1, 0), 1, 0.2, 0.2, 0.2, 0);
                // Note-block "tick" per detik, padanan playNote() asli (API itu sudah lama digantikan
                // playSound + pitch). Nada mengikuti config.sounds.reliving (1-9), dipetakan ke rentang
                // pitch wajar supaya tetap bisa disesuaikan admin tanpa perlu paham satuan pitch Bukkit.
                int noteIndex = Math.max(1, Math.min(9, config.relivingNoteIndex()));
                float pitch = 0.5f + (noteIndex - 1) * (1.5f / 8f);
                victim.playSound(victim.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 1f, pitch);
                reviver.playSound(reviver.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 1f, pitch);
                refreshHud(victim, downed.get(session.victimId()));
                if (session.isComplete()) {
                    completeRevive(session);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // HUD (scoreboard + title)
    // ------------------------------------------------------------------

    private void refreshHud(Player victim, DownedPlayer dp) {
        if (dp == null) {
            return;
        }
        var palette = Msg.hudPalette(config.raw());
        ReviveSession session = reviveByVictim.get(victim.getUniqueId());
        double progress = session != null ? session.progress() : 0;
        String bar = Msg.progressBar(progress, 20);
        String status = dp.isInvulnerable() ? "Roboh" : "Rentan";

        if (config.hudScoreboard()) {
            List<Component> lines = new ArrayList<>();
            lines.add(Msg.parse(config.scoreboardLine(dp.isInvulnerable() ? "baris_status_down" : "baris_status_vulnerable", ""), palette));
            lines.add(Msg.parse(config.scoreboardLine("baris_progress", ""), palette, Msg.placeholder("BAR", bar)));
            lines.add(Msg.parse(config.scoreboardLine("baris_waktu_mati", ""), palette, Msg.placeholder("TIME", Msg.formatSeconds(dp.deathTimeRemaining()))));
            if (dp.isInvulnerable()) {
                lines.add(Msg.parse(config.scoreboardLine("baris_invulnerability", ""), palette, Msg.placeholder("TIME", Msg.formatSeconds(dp.invulnerabilityTimeRemaining()))));
            }
            if (dp.currentReviverId() != null) {
                Player reviverPlayer = Bukkit.getPlayer(dp.currentReviverId());
                lines.add(Msg.parse(config.scoreboardLine("baris_penolong", ""), palette,
                        Msg.placeholder("PLAYER", reviverPlayer != null ? reviverPlayer.getName() : "?")));
            }
            scoreHud.show(victim, Msg.parse(config.scoreboardLine("judul", ""), palette), lines);
        }

        if (config.hudTitle()) {
            Component title = Msg.parse(config.titleTitle(), palette);
            Component subtitle = Msg.parse(config.titleSubtitle(), palette,
                    Msg.placeholder("STATUS", status), Msg.placeholder("BAR", bar));
            victim.showTitle(Title.title(title, subtitle,
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(1200), Duration.ZERO)));
        }
    }

    private Component prefixed(String rawMiniMessage) {
        return prefixed(Msg.parse(rawMiniMessage, Msg.hudPalette(config.raw())));
    }

    private Component prefixed(Component message) {
        return Msg.parse(config.messagePrefix(), Msg.hudPalette(config.raw())).append(message);
    }
}

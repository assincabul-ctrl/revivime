package com.revivemereplica;

import com.revivemereplica.integration.CitizensIntegration;
import com.revivemereplica.model.DownedPlayer;
import com.revivemereplica.model.ReviveSession;
import com.revivemereplica.util.Msg;
import com.revivemereplica.util.WalkSpeedCache;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleGlideEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Locale;
import java.util.UUID;

public final class EventsListener implements Listener {

    private final ReviveManager manager;
    private final ReviveConfig config;
    private final WalkSpeedCache walkSpeedCache;

    public EventsListener(ReviveManager manager, ReviveConfig config, WalkSpeedCache walkSpeedCache) {
        this.manager = manager;
        this.config = config;
        this.walkSpeedCache = walkSpeedCache;
    }

    // ------------------------------------------------------------------
    // Masuk / keluar status down lewat damage
    // ------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        UUID id = victim.getUniqueId();
        if (manager.isForcingRealDeath(id)) {
            return; // biarkan damage paksa forceDeath() lolos apa adanya
        }

        if (manager.isDown(id)) {
            if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
                return; // void selalu mematikan, invulnerable atau tidak
            }
            DownedPlayer dp = manager.downedPlayer(id);
            if (dp != null && dp.isInvulnerable()) {
                event.setCancelled(true);
            }
            // Kalau sudah tidak invulnerable: TIDAK dibatalkan - karena HP terkunci 0.1,
            // damage apa pun yang lolos di sini akan benar-benar mematikan (status "Rentan").
            return;
        }

        if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
            return;
        }
        if (event.getFinalDamage() < victim.getHealth()) {
            return; // bukan damage lethal
        }
        if (!manager.isWorldEnabled(victim.getWorld())) {
            return;
        }
        if (config.reviveVictimEnablePermission() && !victim.hasPermission("ReviveMe.shotdown")) {
            return;
        }
        if (CitizensIntegration.isInstalled() && config.citizensCompatEnable()
                && event instanceof EntityDamageByEntityEvent byEntity
                && CitizensIntegration.isCitizensNpc(byEntity.getDamager()) && !config.citizensDamagedNpc()) {
            return;
        }
        if (config.totemFirst() && isHoldingTotem(victim)) {
            return; // biarkan totem asli bekerja normal, jangan masuk status down
        }

        event.setCancelled(true);
        victim.setHealth(0.1);
        manager.startDown(victim, event);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        if (manager.isDown(victim.getUniqueId())) {
            manager.endDown(victim, ReviveManager.EndReason.DIED);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegainHealth(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof Player player && manager.isDown(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    private static boolean isHoldingTotem(Player player) {
        PlayerInventory inv = player.getInventory();
        return isTotem(inv.getItemInMainHand()) || isTotem(inv.getItemInOffHand());
    }

    private static boolean isTotem(ItemStack item) {
        return item != null && item.getType() == Material.TOTEM_OF_UNDYING;
    }

    // ------------------------------------------------------------------
    // Sneak toggle: trigger/batalkan revive, atau "menyerah" kalau down
    // ------------------------------------------------------------------

    @EventHandler
    public void onSneakToggle(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        boolean nowSneaking = event.isSneaking();

        if (manager.isDown(id)) {
            if (!nowSneaking && config.enableForceDeath()) {
                manager.forceDeath(player);
            }
            return;
        }

        ReviveSession reviving = manager.reviveSessionByReviver(id);
        if (reviving != null) {
            if (nowSneaking) {
                manager.cancelRevive(reviving.victimId());
            }
            return;
        }

        if (nowSneaking) {
            return;
        }
        if (config.revivePlayerEnablePermission() && !player.hasPermission("ReviveMe.reliving")) {
            return;
        }
        for (Player nearby : player.getWorld().getPlayers()) {
            if (nearby.getUniqueId().equals(id)) {
                continue;
            }
            if (manager.isDown(nearby.getUniqueId())
                    && manager.downedPlayer(nearby.getUniqueId()).currentReviverId() == null
                    && player.getLocation().distance(nearby.getLocation()) <= ReviveManager.REVIVE_RANGE_BLOCKS) {
                manager.startRevive(player, nearby);
                break;
            }
        }
    }

    // ------------------------------------------------------------------
    // Jarak & world saat bergerak / teleport
    // ------------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return; // hanya rotasi kepala, abaikan demi performa
        }
        manager.validateReviveDistance(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (manager.isDown(player.getUniqueId()) && event.getTo() != null
                && !manager.isWorldEnabled(event.getTo().getWorld())) {
            manager.endDown(player, ReviveManager.EndReason.DISABLED_WORLD);
        }
        manager.validateReviveDistance(player.getUniqueId());
    }

    // ------------------------------------------------------------------
    // Quit / Join
    // ------------------------------------------------------------------

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (manager.isDown(id)) {
            manager.forceDeath(player);
        }
        ReviveSession reviving = manager.reviveSessionByReviver(id);
        if (reviving != null) {
            manager.cancelRevive(reviving.victimId());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Double cachedWalkSpeed = walkSpeedCache.take(event.getPlayer().getUniqueId());
        if (cachedWalkSpeed != null) {
            event.getPlayer().setWalkSpeed(cachedWalkSpeed.floatValue());
        }
    }

    // ------------------------------------------------------------------
    // Pembatasan aksi selagi down
    // ------------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onTargetByMob(EntityTargetEvent event) {
        if (event.getTarget() instanceof Player target && manager.isDown(target.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!manager.isDown(player.getUniqueId())) {
            return;
        }
        String label = event.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        if (config.commandsBlacklist().stream().anyMatch(blocked -> blocked.equalsIgnoreCase(label))) {
            event.setCancelled(true);
            player.sendMessage(Msg.parse(config.messagePrefix(), Msg.hudPalette(config.raw()))
                    .append(Msg.parse(config.message("commandBlocked"), Msg.hudPalette(config.raw()))));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player shooter && manager.isDown(shooter.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onVehicleEnter(VehicleEnterEvent event) {
        if (event.getEntered() instanceof Player player && manager.isDown(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onToggleGlide(PlayerToggleGlideEvent event) {
        if (event.isGliding() && manager.isDown(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockInteract(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL) {
            return;
        }
        if (manager.isDown(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player viewer && manager.isDown(viewer.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------
    // Item-steal (opsional, default mati)
    // ------------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (!config.itemSteal()) {
            return;
        }
        if (!(event.getRightClicked() instanceof Player victim)) {
            return;
        }
        Player looter = event.getPlayer();
        if (!manager.isDown(victim.getUniqueId())) {
            return;
        }
        DownedPlayer dp = manager.downedPlayer(victim.getUniqueId());
        if (dp.isInvulnerable()) {
            return;
        }
        if (config.itemStealPlayerPermission() && !looter.hasPermission("ReviveMe.ItemStealPlayer")) {
            return;
        }
        if (config.itemStealVictimPermission() && !victim.hasPermission("ReviveMe.ItemStealVictim")) {
            return;
        }
        event.setCancelled(true);
        looter.openInventory(victim.getInventory());
    }
}

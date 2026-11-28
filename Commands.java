package com.revivemereplica;

import com.revivemereplica.util.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class Commands implements CommandExecutor {

    private final ReviveMeReplicaPlugin plugin;
    private final ReviveManager manager;
    private final ReviveConfig config;

    public Commands(ReviveMeReplicaPlugin plugin, ReviveManager manager, ReviveConfig config) {
        this.plugin = plugin;
        this.manager = manager;
        this.config = config;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "revive" -> handleRevive(sender, args);
            case "down" -> handleDown(sender, args);
            case "reload" -> handleReload(sender);
            case "debug" -> handleDebug(sender);
            case "mdisable" -> handleMDisable(sender);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("ReviveMeReplica v" + plugin.getPluginMeta().getVersion()));
        sender.sendMessage(Component.text("/reviveme revive <player> - paksa revive pemain"));
        sender.sendMessage(Component.text("/reviveme down <player> - paksa jatuhkan status down"));
        sender.sendMessage(Component.text("/reviveme reload - muat ulang config.yml"));
        sender.sendMessage(Component.text("/reviveme debug - toggle mode debug"));
        sender.sendMessage(Component.text("/reviveme mdisable - matikan notifikasi update/promo"));
    }

    private boolean checkPermission(CommandSender sender, String permission) {
        if (!sender.hasPermission(permission)) {
            sender.sendMessage(Msg.parse(config.message("noPermission"),
                    Msg.hudPalette(config.raw()), Msg.placeholder("PERMISSION", permission)));
            return false;
        }
        return true;
    }

    private void handleRevive(CommandSender sender, String[] args) {
        if (!checkPermission(sender, "ReviveMe.revive.others")) {
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Component.text("Pemakaian: /reviveme revive <player>"));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null || !manager.isDown(target.getUniqueId())) {
            sender.sendMessage(Component.text("Pemain tidak online atau sedang tidak dalam status down."));
            return;
        }
        manager.endDown(target, ReviveManager.EndReason.REVIVED);
        sender.sendMessage(Component.text(target.getName() + " berhasil direvive paksa."));
    }

    private void handleDown(CommandSender sender, String[] args) {
        if (!checkPermission(sender, "ReviveMe.down.others")) {
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Component.text("Pemakaian: /reviveme down <player>"));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null || manager.isDown(target.getUniqueId())) {
            sender.sendMessage(Component.text("Pemain tidak online atau sudah dalam status down."));
            return;
        }
        manager.startDown(target, null);
        sender.sendMessage(Component.text(target.getName() + " dipaksa masuk status down."));
    }

    private void handleReload(CommandSender sender) {
        if (!checkPermission(sender, "ReviveMe.reload")) {
            return;
        }
        config.reload();
        sender.sendMessage(Msg.parse(config.message("reloadSuccess"), Msg.hudPalette(config.raw())));
    }

    private void handleDebug(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Command ini hanya bisa dipakai pemain."));
            return;
        }
        if (!checkPermission(sender, "ReviveMe.debug")) {
            return;
        }
        boolean nowOn = manager.toggleDebug(player.getUniqueId());
        sender.sendMessage(Component.text("Mode debug: " + (nowOn ? "ON" : "OFF")));
    }

    private void handleMDisable(CommandSender sender) {
        // Tanpa cek permission - identik dengan perilaku plugin asli.
        plugin.disableLegacyPromoForSession();
        sender.sendMessage(Component.text("Notifikasi update/promo dimatikan untuk sesi server ini."));
    }
}

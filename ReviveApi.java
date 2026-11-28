package com.revivemereplica;

import com.revivemereplica.model.DownedPlayer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * API statis untuk dipakai plugin/scripting lain (mis. Skript), padanan dari
 * ReviveMeApi.java di plugin asli. Nama-nama method dipertahankan mirip
 * dengan aslinya supaya script lama yang mungkin pernah memanggilnya tetap
 * mudah disesuaikan.
 */
public final class ReviveApi {

    private static ReviveManager manager;

    private ReviveApi() {
    }

    static void bind(ReviveManager manager) {
        ReviveApi.manager = manager;
    }

    public static boolean isDown(Player player) {
        requireBound();
        return manager.isDown(player.getUniqueId());
    }

    public static boolean isBeingRevived(Player player) {
        requireBound();
        return manager.isDown(player.getUniqueId()) && manager.downedPlayer(player.getUniqueId()).isBeingRevived();
    }

    /** Sisa waktu (detik) sebelum dipaksa mati, atau -1 kalau pemain tidak sedang down. */
    public static int downTimeRemaining(Player player) {
        requireBound();
        if (!manager.isDown(player.getUniqueId())) {
            return -1;
        }
        return manager.downedPlayer(player.getUniqueId()).deathTimeRemaining();
    }

    public static void forceDown(Player player) {
        requireBound();
        manager.startDown(player, null);
    }

    public static void forceRevive(Player player) {
        requireBound();
        if (manager.isDown(player.getUniqueId())) {
            manager.endDown(player, ReviveManager.EndReason.REVIVED);
        }
    }

    public static void reviveAll() {
        requireBound();
        List<Player> targets = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (manager.isDown(player.getUniqueId())) {
                targets.add(player);
            }
        }
        for (Player player : targets) {
            manager.endDown(player, ReviveManager.EndReason.REVIVED);
        }
    }

    private static void requireBound() {
        if (manager == null) {
            throw new IllegalStateException("ReviveApi dipanggil sebelum ReviveMeReplica selesai enable.");
        }
    }
}

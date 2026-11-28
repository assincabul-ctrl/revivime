package com.revivemereplica.integration;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;

/**
 * Padanan dari CitizensListener.java di plugin asli. Citizens menandai setiap
 * NPC yang dia buat dengan Bukkit metadata key {@code "NPC"} pada entity-nya —
 * ini konvensi API Citizens yang stabil dan terdokumentasi, bukan tebakan.
 * Dengan begitu kita tidak perlu hard compile-dependency ke Citizens.jar sama
 * sekali untuk fitur ini.
 */
public final class CitizensIntegration {

    private CitizensIntegration() {
    }

    public static boolean isInstalled() {
        return Bukkit.getPluginManager().getPlugin("Citizens") != null;
    }

    /** true kalau entity ini adalah NPC Citizens (bukan pemain sungguhan). */
    public static boolean isCitizensNpc(Entity entity) {
        return entity.hasMetadata("NPC");
    }
}

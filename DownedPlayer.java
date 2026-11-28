package com.revivemereplica.model;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.UUID;

/**
 * Menyimpan seluruh state yang perlu diingat selama satu pemain berada dalam
 * status "down" (roboh) — padanan dari apa yang di plugin asli disimpan di
 * beberapa map statis terpisah di dalam ReviveManager. Di sini kami gabungkan
 * jadi satu objek per pemain supaya lebih mudah dirawat dan tidak ada map yang
 * lupa dibersihkan saat status berakhir (salah satu sumber bug di source asli
 * yang ingin kami hindari).
 */
public final class DownedPlayer {

    private final UUID victimId;
    private final GameMode previousGameMode;
    private final double previousWalkSpeed;

    /** Event damage lethal terakhir yang memicu status down — diputar ulang saat forceDeath(). */
    private EntityDamageEvent lastLethalDamage;

    private int deathTimeRemaining;
    private int invulnerabilityTimeRemaining;

    /** UUID pemain yang sedang merevive korban ini, atau null kalau belum ada. */
    private UUID currentReviverId;

    /** Lokasi blok barrier client-side yang sedang ditampilkan di atas kepala korban, kalau ada. */
    private Location currentBarrierBlock;

    private boolean debugLogged;

    public DownedPlayer(UUID victimId, GameMode previousGameMode, double previousWalkSpeed,
                         EntityDamageEvent lastLethalDamage, int deathDelaySeconds, int invulnerabilityDelaySeconds) {
        this.victimId = victimId;
        this.previousGameMode = previousGameMode;
        this.previousWalkSpeed = previousWalkSpeed;
        this.lastLethalDamage = lastLethalDamage;
        this.deathTimeRemaining = deathDelaySeconds;
        this.invulnerabilityTimeRemaining = invulnerabilityDelaySeconds;
    }

    public UUID victimId() {
        return victimId;
    }

    public GameMode previousGameMode() {
        return previousGameMode;
    }

    public double previousWalkSpeed() {
        return previousWalkSpeed;
    }

    public EntityDamageEvent lastLethalDamage() {
        return lastLethalDamage;
    }

    public void setLastLethalDamage(EntityDamageEvent event) {
        this.lastLethalDamage = event;
    }

    public int deathTimeRemaining() {
        return deathTimeRemaining;
    }

    public void decrementDeathTime() {
        this.deathTimeRemaining--;
    }

    public int invulnerabilityTimeRemaining() {
        return invulnerabilityTimeRemaining;
    }

    public boolean isInvulnerable() {
        return invulnerabilityTimeRemaining > 0;
    }

    public void decrementInvulnerabilityTime() {
        if (invulnerabilityTimeRemaining > 0) {
            invulnerabilityTimeRemaining--;
        }
    }

    public UUID currentReviverId() {
        return currentReviverId;
    }

    public void setCurrentReviverId(UUID reviverId) {
        this.currentReviverId = reviverId;
    }

    public boolean isBeingRevived() {
        return currentReviverId != null;
    }

    public Location currentBarrierBlock() {
        return currentBarrierBlock;
    }

    public void setCurrentBarrierBlock(Location location) {
        this.currentBarrierBlock = location;
    }

    public boolean debugLogged() {
        return debugLogged;
    }

    public void markDebugLogged() {
        this.debugLogged = true;
    }
}

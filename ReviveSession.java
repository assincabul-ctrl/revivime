package com.revivemereplica.model;

import java.util.UUID;

/**
 * Satu proses revive yang sedang berjalan: siapa penolongnya, siapa
 * korbannya, dan sudah berapa detik berjalan dari total relivingTime yang
 * dibutuhkan.
 */
public final class ReviveSession {

    private final UUID reviverId;
    private final UUID victimId;
    private final int requiredSeconds;
    private int elapsedSeconds;

    public ReviveSession(UUID reviverId, UUID victimId, int requiredSeconds) {
        this.reviverId = reviverId;
        this.victimId = victimId;
        this.requiredSeconds = requiredSeconds;
    }

    public UUID reviverId() {
        return reviverId;
    }

    public UUID victimId() {
        return victimId;
    }

    public int requiredSeconds() {
        return requiredSeconds;
    }

    public int elapsedSeconds() {
        return elapsedSeconds;
    }

    public void tick() {
        elapsedSeconds++;
    }

    public boolean isComplete() {
        return elapsedSeconds >= requiredSeconds;
    }

    /** Progress 0.0 - 1.0, dipakai untuk menggambar progress bar ASCII di HUD. */
    public double progress() {
        return Math.min(1.0, elapsedSeconds / (double) requiredSeconds);
    }
}

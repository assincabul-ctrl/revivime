package com.revivemereplica.util;

import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

public final class NearbyPlayers {

    private NearbyPlayers() {
    }

    /** Radius jarak pandang untuk sinkronisasi pose "roboh" ke pemain lain. */
    public static final double POSE_BROADCAST_RADIUS = 48.0;

    public static List<Player> around(Player center, double radius) {
        return center.getWorld().getPlayers().stream()
                .filter(p -> p.getUniqueId() != center.getUniqueId())
                .filter(p -> p.getWorld().equals(center.getWorld()))
                .filter(p -> p.getLocation().distanceSquared(center.getLocation()) <= radius * radius)
                .collect(Collectors.toList());
    }
}

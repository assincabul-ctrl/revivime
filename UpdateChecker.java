package com.revivemereplica.util;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.util.Scanner;
import java.util.function.Consumer;

/**
 * Padanan dari utils/UpdateChecker.java di plugin asli. Dipertahankan sesuai
 * keputusan Anda ("pertahankan persis seperti asli"): plugin ini akan
 * mengecek resource SpigotMC milik ReviveMe ASLI (faviorivarola, resource id
 * 78184) dan menampilkan info ke OP kalau versi SpigotMC lebih baru dari versi
 * jar yang terpasang — ini memang perilaku plugin lama, bukan sesuatu yang
 * kami tambahkan. Matikan lewat config {@code legacyUpdateAndPromoMessage.enable: false}
 * atau command {@code /reviveme mdisable}.
 */
public final class UpdateChecker {

    private final Plugin plugin;
    private final int spigotResourceId;

    public UpdateChecker(Plugin plugin, int spigotResourceId) {
        this.plugin = plugin;
        this.spigotResourceId = spigotResourceId;
    }

    public void fetchLatestVersion(Consumer<String> onResult) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                URL url = URI.create("https://api.spigotmc.org/legacy/update.php?resource=" + spigotResourceId).toURL();
                try (InputStream in = url.openStream(); Scanner scanner = new Scanner(in)) {
                    if (scanner.hasNext()) {
                        onResult.accept(scanner.next());
                    }
                }
            } catch (IOException exception) {
                plugin.getLogger().info("Tidak bisa mengecek update (tidak fatal): " + exception.getMessage());
            }
        });
    }
}

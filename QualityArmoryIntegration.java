package com.revivemereplica.integration;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.logging.Level;

/**
 * Padanan dari QualityArmoryListener.java di plugin asli. Sama seperti
 * {@link CrackShotIntegration}: kerangka deteksi plugin & config sudah
 * lengkap, tapi pendaftaran listener event penembakan QualityArmory yang
 * sesungguhnya belum dikerjakan karena saya tidak punya akses ke jar/API
 * QualityArmory asli untuk memverifikasi nama event yang benar. Lihat
 * Javadoc {@link CrackShotIntegration} untuk penjelasan lengkap & cara
 * melengkapinya.
 */
public final class QualityArmoryIntegration {

    private final Plugin plugin;
    private boolean warned;

    public QualityArmoryIntegration(Plugin plugin) {
        this.plugin = plugin;
    }

    public static boolean isInstalled() {
        return Bukkit.getPluginManager().getPlugin("QualityArmory") != null;
    }

    /** Dipanggil saat QualityArmoryCompatibility.enable: true di config. */
    public void register() {
        if (!warned) {
            warned = true;
            plugin.getLogger().log(Level.WARNING,
                    "Integrasi QualityArmory diaktifkan di config, tapi event penembakan QualityArmory "
                            + "yang sesungguhnya belum terpasang (lihat Javadoc kelas CrackShotIntegration "
                            + "untuk penjelasan). Pemain yang down untuk saat ini TETAP BISA memakai senjata "
                            + "QualityArmory.");
        }
    }
}

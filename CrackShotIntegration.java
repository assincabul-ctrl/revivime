package com.revivemereplica.integration;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.logging.Level;

/**
 * Padanan dari CrackShotListener.java di plugin asli (membatalkan "siap
 * tembak" dari plugin senjata CrackShot kalau shooter sedang down, default
 * mati, opt-in lewat {@code CrackShotCompatibility.useWeaponIfDamaged}).
 *
 * <p><b>Transparansi penting:</b> saya tidak punya akses ke jar CrackShot
 * asli maupun dokumentasi API event-nya (lingkungan ini tanpa internet), jadi
 * saya TIDAK menebak nama kelas event CrackShot yang sebenarnya — menebak
 * salah berisiko menimbulkan kode yang terlihat benar tapi sebenarnya tidak
 * pernah memblokir apa pun. Kerangka deteksi plugin & config sudah lengkap;
 * yang BELUM dikerjakan adalah pendaftaran listener event CrackShot yang
 * sesungguhnya. Kalau Anda bisa memberi saya nama plugin API CrackShot yang
 * Anda pakai (atau jar-nya), saya akan segera melengkapi bagian ini di
 * revisi berikutnya.
 */
public final class CrackShotIntegration {

    private final Plugin plugin;
    private boolean warned;

    public CrackShotIntegration(Plugin plugin) {
        this.plugin = plugin;
    }

    public static boolean isInstalled() {
        return Bukkit.getPluginManager().getPlugin("CrackShot") != null;
    }

    /** Dipanggil saat CrackShotCompatibility.enable: true di config. */
    public void register() {
        if (!warned) {
            warned = true;
            plugin.getLogger().log(Level.WARNING,
                    "Integrasi CrackShot diaktifkan di config, tapi event penembakan CrackShot yang "
                            + "sesungguhnya belum terpasang (lihat Javadoc kelas CrackShotIntegration). "
                            + "Pemain yang down untuk saat ini TETAP BISA memakai senjata CrackShot.");
        }
    }
}

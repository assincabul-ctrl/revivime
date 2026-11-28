package com.revivemereplica.nms;

import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Field;
import java.util.List;
import java.util.logging.Level;

/**
 * Plugin ReviveMe asli memaksa tubuh korban terlihat "merayap" oleh pemain
 * lain lewat packet metadata entity mentah, ditulis ulang per revisi
 * Minecraft (lihat docs/01-ANALISIS-PLUGIN-ASLI.md bagian 3.2 & 8). Kelas ini
 * adalah padanannya khusus untuk 1.21.1, sesuai keputusan Anda untuk tetap
 * memakai pendekatan NMS internal daripada library pihak ketiga.
 *
 * <p>Berbeda dari plugin asli yang membungkus kegagalan reflection dalam
 * {@code catch (Exception e) {}} kosong (sehingga gagal secara senyap), kelas
 * ini SENGAJA mencetak satu warning jelas ke console kalau field internal
 * yang dicari tidak ditemukan — supaya kalau Mojang mengganti nama field ini
 * di update Minecraft berikutnya, pemilik server langsung tahu, bukan baru
 * sadar setelah pemain komplain fitur visualnya tidak muncul.
 *
 * <p>Ini murni lapisan PENGUAT. Mekanisme inti status "down" (barrier block,
 * walk speed, blokir aksi, dsb — lihat {@code ReviveManager}) sama sekali
 * tidak bergantung pada kelas ini, dan {@code Player#setSwimming(true)} lewat
 * API publik Bukkit tetap dipanggil sebagai jalur utama yang tidak mungkin
 * putus hanya karena internal server berubah.
 */
public final class PoseBroadcaster {

    private final Plugin plugin;
    private EntityDataAccessor<Pose> poseAccessor;
    private boolean available;
    private boolean runtimeWarningShown;

    public PoseBroadcaster(Plugin plugin) {
        this.plugin = plugin;
        init();
    }

    @SuppressWarnings("unchecked")
    private void init() {
        try {
            Field field = Entity.class.getDeclaredField("DATA_POSE");
            field.setAccessible(true);
            this.poseAccessor = (EntityDataAccessor<Pose>) field.get(null);
            this.available = true;
            plugin.getLogger().info("Penguat pose NMS (1.21.1) aktif.");
        } catch (ReflectiveOperationException | ClassCastException exception) {
            this.available = false;
            plugin.getLogger().log(Level.WARNING,
                    "Tidak bisa mengaktifkan penguat pose \"roboh\" lewat packet NMS (field internal "
                            + "Entity#DATA_POSE tidak ditemukan pada build server ini, kemungkinan karena "
                            + "versi/patch server berbeda dari yang ditarget plugin ini). Fitur visual utama "
                            + "tetap berjalan lewat Player#setSwimming() API publik — hanya penguat paket "
                            + "mentah ini yang nonaktif. Detail teknis untuk dilaporkan: " + exception, exception);
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /** Paksa kirim ulang pose SWIMMING korban ke satu pemain pengamat tertentu. */
    public void broadcastSwimmingPose(Player victim, Player viewer) {
        sendPose(victim, viewer, Pose.SWIMMING);
    }

    /** Kirim pose STANDING sekali saat status down berakhir, supaya transisi terlihat rapi. */
    public void broadcastStandingPose(Player victim, Player viewer) {
        sendPose(victim, viewer, Pose.STANDING);
    }

    private void sendPose(Player victim, Player viewer, Pose pose) {
        if (!available) {
            return;
        }
        try {
            ServerPlayer victimHandle = ((CraftPlayer) victim).getHandle();
            ServerPlayer viewerHandle = ((CraftPlayer) viewer).getHandle();
            SynchedEntityData.DataValue<Pose> dataValue = SynchedEntityData.DataValue.create(poseAccessor, pose);
            ClientboundSetEntityDataPacket packet =
                    new ClientboundSetEntityDataPacket(victimHandle.getId(), List.of(dataValue));
            viewerHandle.connection.send(packet);
        } catch (Exception exception) {
            if (!runtimeWarningShown) {
                runtimeWarningShown = true;
                available = false;
                plugin.getLogger().log(Level.WARNING,
                        "Penguat pose NMS berhenti berfungsi saat runtime, dimatikan otomatis untuk sisa "
                                + "sesi ini (fallback setSwimming() tetap aktif, pemain tetap terlihat 'roboh' "
                                + "walau transisinya mungkin sedikit kurang mulus). Detail: " + exception, exception);
            }
        }
    }
}

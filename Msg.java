package com.revivemereplica.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Helper kecil untuk mem-parsing teks MiniMessage dari config.yml, termasuk
 * tag warna kustom <hud_dasar>/<hud_aksen>/<hud_teks> yang nilainya diambil
 * dari config (palet cokelat/emas/putih) supaya admin server bisa mengganti
 * skema warna tanpa perlu edit kode.
 */
public final class Msg {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private Msg() {
    }

    /** Resolver 3 warna HUD, dibaca ulang dari config supaya ikut berubah saat /reviveme reload. */
    public static TagResolver hudPalette(FileConfiguration config) {
        TextColor dasar = parseHex(config.getString("hud.colorDasar"), "#6F4E2F");
        TextColor aksen = parseHex(config.getString("hud.colorAksen"), "#D4AF37");
        TextColor teks = parseHex(config.getString("hud.colorTeks"), "#F5F3EE");
        return TagResolver.resolver(
                TagResolver.resolver("hud_dasar", Tag.styling(dasar)),
                TagResolver.resolver("hud_aksen", Tag.styling(aksen)),
                TagResolver.resolver("hud_teks", Tag.styling(teks))
        );
    }

    private static TextColor parseHex(String raw, String fallback) {
        TextColor color = raw != null ? TextColor.fromHexString(raw) : null;
        return color != null ? color : TextColor.fromHexString(fallback);
    }

    public static Component parse(String raw, TagResolver... resolvers) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        return MINI.deserialize(raw, resolvers);
    }

    public static TagResolver placeholder(String name, String value) {
        return TagResolver.resolver(name, Tag.inserting(Component.text(value == null ? "" : value)));
    }

    /** Progress bar ASCII, padanan visual dari progress bar "█" di plugin asli. */
    public static String progressBar(double progress, int length) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, progress)) * length);
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(i < filled ? '\u2588' : '\u2591');
        }
        return sb.toString();
    }

    public static String formatSeconds(int totalSeconds) {
        int m = Math.max(0, totalSeconds) / 60;
        int s = Math.max(0, totalSeconds) % 60;
        return (m > 0 ? m + "m " : "") + s + "s";
    }
}

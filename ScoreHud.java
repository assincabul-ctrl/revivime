package com.revivemereplica.util;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;

import java.util.List;

/**
 * Plugin asli (utils/Spigboard.java) memakai akal-akalan "team prefix" untuk
 * menyiasati batas 16 karakter per baris scoreboard di era pre-1.13. Paper
 * modern menerima {@link Component} penuh langsung di {@link Team#prefix},
 * jadi akal-akalan itu sudah tidak dibutuhkan lagi — kelas ini membangun
 * scoreboard yang secara visual setara, dengan API yang jauh lebih sederhana.
 */
public final class ScoreHud {

    private static final String OBJECTIVE_NAME = "revivemereplica";

    private final ScoreboardManager manager;

    public ScoreHud(ScoreboardManager manager) {
        this.manager = manager;
    }

    /** Tampilkan scoreboard baru untuk pemain ini, menimpa scoreboard sebelumnya kalau ada. */
    public void show(Player player, Component title, List<Component> linesTopToBottom) {
        Scoreboard board = manager.getNewScoreboard();
        Objective objective = board.registerNewObjective(OBJECTIVE_NAME, Criteria.DUMMY, title);
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);

        int score = linesTopToBottom.size();
        for (int i = 0; i < linesTopToBottom.size(); i++) {
            String entry = invisibleEntry(i);
            Team team = board.registerNewTeam("line" + i);
            team.addEntry(entry);
            team.prefix(linesTopToBottom.get(i));
            objective.getScore(entry).setScore(score--);
        }

        player.setScoreboard(board);
    }

    /** Kembalikan pemain ke scoreboard utama server (dipakai saat status down/revive berakhir). */
    public void clear(Player player) {
        player.setScoreboard(manager.getMainScoreboard());
    }

    private static String invisibleEntry(int index) {
        // Kombinasi kode warna yang tidak terlihat, unik per baris agar tidak bentrok antar entry.
        StringBuilder sb = new StringBuilder();
        String hex = Integer.toHexString(index + 1);
        for (char c : hex.toCharArray()) {
            sb.append('\u00A7').append(c);
        }
        return sb.toString();
    }
}

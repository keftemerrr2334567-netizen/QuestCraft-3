package com.questcraft;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/** SaveDataSystem + PlayerStatsSystem: единое хранилище данных игроков и торговцев (JSON в папке мира). */
public final class Data {
    public static class PlayerData {
        public String name = "";
        public long coins = 0;
        public int kills = 0;
        public int deaths = 0;
        public int questsDone = 0;
        public Set<String> completed = new HashSet<>();
        public Map<String, Integer> sold = new HashMap<>();
        public int soldCycle = -1;
        public Map<String, Integer> killProgress = new HashMap<>();
    }

    public static class Mine {
        public String dim;
        public int x, y, z;
        public int half;
        public int depth;
        public long last;
    }

    public static class State {
        public List<Mine> mines = new ArrayList<>();
        public Map<String, PlayerData> players = new HashMap<>();
        public long cycleStart = 0;
        public int cycle = 0;
        public List<Integer> activeOffers = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static State state = new State();
    private static Path file;

    private Data() {}

    public static void load(MinecraftServer server) {
        file = server.getSavePath(WorldSavePath.ROOT).resolve("questcraft_data.json");
        state = new State();
        if (Files.exists(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                State loaded = GSON.fromJson(r, State.class);
                if (loaded != null) {
                    state = loaded;
                    if (state.players == null) state.players = new HashMap<>();
                    if (state.activeOffers == null) state.activeOffers = new ArrayList<>();
                    if (state.mines == null) state.mines = new ArrayList<>();
                }
            } catch (Exception e) {
                QuestCraft.LOG.error("Не удалось прочитать questcraft_data.json, делаю резервную копию", e);
                try {
                    Files.copy(file, file.resolveSibling("questcraft_data.json.broken"), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {
                }
            }
        }
    }

    public static void save() {
        if (file == null) return;
        Path tmp = file.resolveSibling("questcraft_data.json.tmp");
        try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            GSON.toJson(state, w);
        } catch (IOException e) {
            QuestCraft.LOG.error("Ошибка сохранения данных QuestCraft", e);
            return;
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e2) {
                QuestCraft.LOG.error("Ошибка замены файла данных QuestCraft", e2);
            }
        }
    }

    public static State state() {
        return state;
    }

    public static PlayerData get(UUID id) {
        PlayerData pd = state.players.computeIfAbsent(id.toString(), k -> new PlayerData());
        if (pd.completed == null) pd.completed = new HashSet<>();
        if (pd.sold == null) pd.sold = new HashMap<>();
        if (pd.killProgress == null) pd.killProgress = new HashMap<>();
        return pd;
    }
}

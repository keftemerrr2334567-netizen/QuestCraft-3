package com.questcraft.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.questcraft.HudPayload;
import com.questcraft.QuestCraft;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** QuestCraftHUD: боковая панель справа. Команда: /qchud [coins|kills|deaths|quests]. */
public class QuestCraftClient implements ClientModInitializer {
    public static class HudSettings {
        public boolean enabled = true;
        public boolean coins = true;
        public boolean kills = true;
        public boolean deaths = true;
        public boolean quests = true;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static HudSettings settings = new HudSettings();
    private static HudPayload data = null;

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("questcraft-hud.json");
    }

    private static void loadSettings() {
        if (Files.exists(path())) {
            try (Reader r = Files.newBufferedReader(path(), StandardCharsets.UTF_8)) {
                HudSettings s = GSON.fromJson(r, HudSettings.class);
                if (s != null) settings = s;
            } catch (Exception e) {
                QuestCraft.LOG.error("Ошибка чтения questcraft-hud.json", e);
            }
        }
    }

    private static void saveSettings() {
        try (Writer w = Files.newBufferedWriter(path(), StandardCharsets.UTF_8)) {
            GSON.toJson(settings, w);
        } catch (Exception e) {
            QuestCraft.LOG.error("Ошибка записи questcraft-hud.json", e);
        }
    }

    @Override
    public void onInitializeClient() {
        loadSettings();

        ClientPlayNetworking.registerGlobalReceiver(HudPayload.ID, (payload, context) -> data = payload);

        HudElementRegistry.addLast(QuestCraft.id("stats"), QuestCraftClient::render);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommandManager.literal("qchud")
                    .executes(c -> {
                        settings.enabled = !settings.enabled;
                        saveSettings();
                        c.getSource().sendFeedback(Text.literal("HUD QuestCraft: " + (settings.enabled ? "включён" : "выключен")));
                        return 1;
                    });
            root.then(toggle("coins", v -> settings.coins = v, () -> settings.coins));
            root.then(toggle("kills", v -> settings.kills = v, () -> settings.kills));
            root.then(toggle("deaths", v -> settings.deaths = v, () -> settings.deaths));
            root.then(toggle("quests", v -> settings.quests = v, () -> settings.quests));
            dispatcher.register(root);
        });
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> toggle(String name, Consumer<Boolean> setter,
                                                                           java.util.function.Supplier<Boolean> getter) {
        return ClientCommandManager.literal(name).executes(c -> {
            boolean now = !getter.get();
            setter.accept(now);
            saveSettings();
            c.getSource().sendFeedback(Text.literal("Строка «" + name + "»: " + (now ? "показана" : "скрыта")));
            return 1;
        });
    }

    private static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!settings.enabled || data == null || mc.options.hudHidden) return;

        List<String> lines = new ArrayList<>();
        lines.add("§6QuestCraft");
        lines.add("§f" + data.name());
        if (settings.coins) lines.add("§eМонеты: §f" + data.coins());
        if (settings.kills) lines.add("§aУбийства: §f" + data.kills());
        if (settings.deaths) lines.add("§cСмерти: §f" + data.deaths());
        if (settings.quests) lines.add("§bКвесты: §f" + data.quests());

        int width = 0;
        for (String l : lines) width = Math.max(width, mc.textRenderer.getWidth(l));
        int lineH = 10;
        int boxW = width + 8;
        int boxH = lines.size() * lineH + 6;
        int x = ctx.getScaledWindowWidth() - boxW - 4;
        int y = (ctx.getScaledWindowHeight() - boxH) / 2;

        ctx.fill(x, y, x + boxW, y + boxH, 0x99000000);
        int ty = y + 3;
        for (String l : lines) {
            ctx.drawTextWithShadow(mc.textRenderer, l, x + 4, ty, 0xFFFFFFFF);
            ty += lineH;
        }
    }
}

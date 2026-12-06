package com.questcraft;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ToolMaterial;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class QuestCraft implements ModInitializer {
    public static final String MOD_ID = "questcraft";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    public static Item JAMAL_EGG;
    public static Item CHERRIK_EGG;
    public static Item AUTOMINE_EGG;
    public static Item KATANA;

    private static final Map<UUID, HudPayload> LAST_SENT = new HashMap<>();
    private static int tickCounter = 0;

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    private static Item registerEgg(String name, Npcs.Type type) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id(name));
        return Registry.register(Registries.ITEM, key,
                new SummonEggItem(new Item.Settings().registryKey(key).maxCount(16), type));
    }

    @Override
    public void onInitialize() {
        // Сначала всё регистрируем, потом читаем конфиг (он проверяет существование предметов).
        Enchants.register();

        JAMAL_EGG = registerEgg("jamal_egg", Npcs.Type.JAMAL);
        CHERRIK_EGG = registerEgg("cherrik_egg", Npcs.Type.CHERRIK);

        RegistryKey<Item> mineKey = RegistryKey.of(RegistryKeys.ITEM, id("automine_egg"));
        AUTOMINE_EGG = Registry.register(Registries.ITEM, mineKey,
                new MineItem(new Item.Settings().registryKey(mineKey).maxCount(16)));

        // Катана: высокая скорость атаки (3.0), умеренный урон (5).
        RegistryKey<Item> katanaKey = RegistryKey.of(RegistryKeys.ITEM, id("katana"));
        KATANA = Registry.register(Registries.ITEM, katanaKey,
                new Item(new Item.Settings().registryKey(katanaKey).sword(ToolMaterial.IRON, 2.0f, -1.0f)));

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(e -> {
            e.add(JAMAL_EGG);
            e.add(CHERRIK_EGG);
            e.add(AUTOMINE_EGG);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(e -> e.add(KATANA));

        Config.load();
        Abilities.register();

        PayloadTypeRegistry.playS2C().register(HudPayload.ID, HudPayload.CODEC);

        ServerLifecycleEvents.SERVER_STARTING.register(Data::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> Data.save());

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity p = handler.getPlayer();
            Data.get(p.getUuid()).name = p.getGameProfile().name();
            sendHud(p, true);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_SENT.remove(handler.getPlayer().getUuid()));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickCounter++;
            if (tickCounter % 20 == 0) {
                for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) sendHud(p, false);
            }
            if (tickCounter % 200 == 0) AutoMine.tick(server);
            if (tickCounter % 6000 == 0) Data.save();
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((LivingEntity dead, DamageSource src) -> {
            if (dead instanceof ServerPlayerEntity sp) {
                Data.get(sp.getUuid()).deaths++;
            } else if (src.getAttacker() instanceof ServerPlayerEntity killer && !isNpc(dead)) {
                Data.PlayerData pd = Data.get(killer.getUuid());
                pd.kills++;
                String type = Registries.ENTITY_TYPE.getId(dead.getType()).toString();
                for (Config.Quest q : Config.get().quests) {
                    if (q.isKill() && type.equals(q.killType) && !(q.oneTime && pd.completed.contains(q.id))) {
                        int cur = pd.killProgress.getOrDefault(q.id, 0);
                        if (cur < q.killAmount) pd.killProgress.put(q.id, cur + 1);
                    }
                }
            }
        });

        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            Npcs.Type t = npcType(entity);
            if (t == null || player.isSpectator()) return ActionResult.PASS;
            if (!world.isClient() && hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity sp) {
                Npcs.open(sp, t);
            }
            return ActionResult.SUCCESS;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("qcshop").executes(ctx -> {
                Npcs.openShop(ctx.getSource().getPlayerOrThrow());
                return 1;
            }));
            dispatcher.register(CommandManager.literal("qcbalance").executes(ctx -> {
                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                long bal = Currency.balance(p.getUuid());
                ctx.getSource().sendFeedback(() -> Text.literal("Баланс: " + bal + " монет"), false);
                return 1;
            }));
        });
    }

    private static boolean isNpc(Entity e) {
        return npcType(e) != null;
    }

    private static Npcs.Type npcType(Entity e) {
        for (Npcs.Type t : Npcs.Type.values()) {
            if (e.getCommandTags().contains(t.tag)) return t;
        }
        return null;
    }

    private static void sendHud(ServerPlayerEntity p, boolean force) {
        Data.PlayerData pd = Data.get(p.getUuid());
        HudPayload payload = new HudPayload(p.getGameProfile().name(), pd.coins, pd.kills, pd.deaths, pd.questsDone);
        if (!force && payload.equals(LAST_SENT.get(p.getUuid()))) return;
        LAST_SENT.put(p.getUuid(), payload);
        ServerPlayNetworking.send(p, payload);
    }
}

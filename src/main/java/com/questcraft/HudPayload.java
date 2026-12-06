package com.questcraft;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Пакет сервер -> клиент для боковой панели QuestCraft. */
public record HudPayload(String name, long coins, int kills, int deaths, int quests) implements CustomPayload {
    public static final CustomPayload.Id<HudPayload> ID = new CustomPayload.Id<>(QuestCraft.id("hud"));

    public static final PacketCodec<RegistryByteBuf, HudPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.STRING, HudPayload::name,
            PacketCodecs.VAR_LONG, HudPayload::coins,
            PacketCodecs.VAR_INT, HudPayload::kills,
            PacketCodecs.VAR_INT, HudPayload::deaths,
            PacketCodecs.VAR_INT, HudPayload::quests,
            HudPayload::new
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}

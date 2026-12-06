package com.questcraft;

import com.mojang.serialization.Codec;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/**
 * CustomEnchantmentSystem: уровни способностей хранятся в собственных компонентах предмета,
 * поэтому не нужны datapack-зачарования и не затрагиваются ванильные зачарования.
 */
public final class Enchants {
    public static ComponentType<Integer> CRUSHER;
    public static ComponentType<Integer> DESTROYER;
    public static ComponentType<Integer> LUMBERJACK;

    private Enchants() {}

    private static ComponentType<Integer> reg(String name) {
        return Registry.register(Registries.DATA_COMPONENT_TYPE, QuestCraft.id(name),
                ComponentType.<Integer>builder().codec(Codec.INT).packetCodec(PacketCodecs.VAR_INT).build());
    }

    public static void register() {
        CRUSHER = reg("crusher");
        DESTROYER = reg("destroyer");
        LUMBERJACK = reg("lumberjack");
    }

    public static ComponentType<Integer> byName(String name) {
        if (name == null) return null;
        return switch (name) {
            case "crusher" -> CRUSHER;
            case "destroyer" -> DESTROYER;
            case "lumberjack" -> LUMBERJACK;
            default -> null;
        };
    }

    public static String title(String name) {
        return switch (name) {
            case "crusher" -> "Крушитель";
            case "destroyer" -> "Разрушитель";
            case "lumberjack" -> "Дровосек";
            default -> name;
        };
    }

    public static int level(ItemStack stack, ComponentType<Integer> type) {
        if (stack == null || stack.isEmpty() || type == null) return 0;
        return stack.getOrDefault(type, 0);
    }

    private static String roman(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> String.valueOf(n);
        };
    }

    /** Подходит ли предмет для способности (проверка типа предмета). */
    public static boolean canApply(ItemStack stack, String name) {
        if (stack == null || stack.isEmpty()) return false;
        return switch (name) {
            case "crusher" -> stack.isIn(ItemTags.SWORDS);
            case "destroyer" -> stack.isIn(ItemTags.PICKAXES);
            case "lumberjack" -> stack.isIn(ItemTags.AXES);
            default -> false;
        };
    }

    public static void apply(ItemStack stack, String name, int level) {
        ComponentType<Integer> type = byName(name);
        if (type == null) return;
        stack.set(type, Math.max(1, level));
        refreshLore(stack);
    }

    public static void refreshLore(ItemStack stack) {
        List<Text> lines = new ArrayList<>();
        Config cfg = Config.get();
        int c = level(stack, CRUSHER);
        if (c > 0) {
            lines.add(line("Крушитель " + roman(c) + " — шанс убить с удара: " + Config.chance(cfg.crusherChances, c) + "%"));
        }
        int d = level(stack, DESTROYER);
        if (d > 0) {
            lines.add(line("Разрушитель — копает 3×3 (Shift отключает)"));
        }
        int l = level(stack, LUMBERJACK);
        if (l > 0) {
            lines.add(line("Дровосек " + roman(l) + " — Shift + бревно: шанс " + Config.chance(cfg.lumberjackChances, l) + "%"));
        }
        stack.set(DataComponentTypes.LORE, new LoreComponent(lines));
    }

    private static Text line(String s) {
        return Text.literal(s).styled(st -> st.withItalic(false).withColor(Formatting.LIGHT_PURPLE));
    }
}

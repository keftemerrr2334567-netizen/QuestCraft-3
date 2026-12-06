package com.questcraft;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** Логика зачарований: Крушитель, Разрушитель, Дровосек. */
public final class Abilities {
    private static final Random RNG = new Random();

    private Abilities() {}

    public static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() || hand != Hand.MAIN_HAND || player.isSpectator()) return ActionResult.PASS;
            if (!(player instanceof ServerPlayerEntity sp) || !(world instanceof ServerWorld sw)) return ActionResult.PASS;
            ItemStack tool = sp.getMainHandStack();
            int lvl = Enchants.level(tool, Enchants.CRUSHER);
            if (lvl <= 0) return ActionResult.PASS;
            // Только мобы, не боссы (здоровье > 100) и не NPC QuestCraft.
            if (!(entity instanceof MobEntity target) || target.getMaxHealth() > 100f) return ActionResult.PASS;
            for (Npcs.Type t : Npcs.Type.values()) {
                if (target.getCommandTags().contains(t.tag)) return ActionResult.PASS;
            }
            if (RNG.nextInt(100) >= Config.chance(Config.get().crusherChances, lvl)) return ActionResult.PASS;

            target.damage(sw, sw.getDamageSources().playerAttack(sp), target.getMaxHealth() * 100f);
            tool.damage(1, sp, EquipmentSlot.MAINHAND);
            sp.sendMessage(Text.literal("Крушитель сработал!"), true);
            return ActionResult.SUCCESS;
        });

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world.isClient() || !(world instanceof ServerWorld sw) || !(player instanceof ServerPlayerEntity sp)) return;
            ItemStack tool = sp.getMainHandStack();
            if (tool.isEmpty()) return;
            if (Enchants.level(tool, Enchants.DESTROYER) > 0 && !sp.isSneaking()) {
                destroy3x3(sw, sp, tool, pos, state);
            }
            int lj = Enchants.level(tool, Enchants.LUMBERJACK);
            if (lj > 0 && sp.isSneaking() && state.isIn(BlockTags.LOGS)) {
                fellTree(sw, sp, tool, pos, state, lj);
            }
        });
    }

    private static boolean toolLow(ItemStack tool) {
        return tool.isEmpty() || tool.getMaxDamage() - tool.getDamage() <= 2;
    }

    private static BlockPos offset(Direction.Axis axis, BlockPos c, int a, int b) {
        return switch (axis) {
            case Y -> c.add(a, 0, b);
            case X -> c.add(0, a, b);
            case Z -> c.add(a, b, 0);
        };
    }

    private static void destroy3x3(ServerWorld sw, ServerPlayerEntity sp, ItemStack tool, BlockPos center, BlockState broken) {
        Direction.Axis axis = Math.abs(sp.getPitch()) > 50f ? Direction.Axis.Y : sp.getHorizontalFacing().getAxis();
        float maxHardness = Config.get().destroyerMaxHardness;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) continue;
                if (toolLow(tool)) return; // не ломаем инструмент полностью
                BlockPos p = offset(axis, center, a, b);
                BlockState s = sw.getBlockState(p);
                if (s.isAir() || s.hasBlockEntity()) continue;
                float h = s.getHardness(sw, p);
                if (h < 0 || h > maxHardness) continue;      // бедрок, обсидиан и т.п. не трогаем
                if (!tool.isSuitableFor(s)) continue;         // только подходящие блоки
                if (!sp.canModifyAt(sw, p)) continue;         // защищённая территория
                sw.breakBlock(p, true, sp);
                tool.damage(1, sp, EquipmentSlot.MAINHAND);
                if (tool.isEmpty()) return;
            }
        }
    }

    private static void fellTree(ServerWorld sw, ServerPlayerEntity sp, ItemStack tool, BlockPos start, BlockState broken, int level) {
        if (RNG.nextInt(100) >= Config.chance(Config.get().lumberjackChances, level)) {
            sp.sendMessage(Text.literal("Дровосек не сработал."), true);
            return;
        }
        int limit = Config.get().maxTreeBlocks;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        int cut = 0;
        while (!queue.isEmpty() && cut < limit) {
            BlockPos cur = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos n = cur.add(dx, dy, dz);
                        if (!seen.add(n)) continue;
                        BlockState s = sw.getBlockState(n);
                        if (!s.isOf(broken.getBlock())) continue;     // тот же тип дерева
                        if (toolLow(tool)) {
                            sp.sendMessage(Text.literal("Топор слишком изношен для рубки."), true);
                            return;
                        }
                        if (cut >= limit) return;                     // защита от чрезмерной нагрузки
                        if (!sp.canModifyAt(sw, n)) continue;
                        sw.breakBlock(n, true, sp);
                        tool.damage(1, sp, EquipmentSlot.MAINHAND);
                        cut++;
                        queue.add(n);
                        if (tool.isEmpty()) return;
                    }
                }
            }
        }
        sp.sendMessage(Text.literal("Дровосек: срублено брёвен — " + cut), true);
    }
}

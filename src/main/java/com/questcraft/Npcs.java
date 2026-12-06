package com.questcraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LanternBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/** NPCSystem: постройки и NPC Джамал / Черрик. */
public final class Npcs {
    public enum Type {
        JAMAL("qc_jamal", "Джамал", 3, 5),
        CHERRIK("qc_cherrik", "Черрик", 2, 5);

        public final String tag;
        public final String displayName;
        public final int half;
        public final int height;

        Type(String tag, String displayName, int half, int height) {
            this.tag = tag;
            this.displayName = displayName;
            this.half = half;
            this.height = height;
        }
    }

    private Npcs() {}

    public static String checkSite(ServerPlayerEntity player, ServerWorld w, BlockPos ground, Type t) {
        return checkSite(player, w, ground, t.half, t.height);
    }

    /** null — можно строить; иначе текст причины отказа. */
    public static String checkSite(ServerPlayerEntity player, ServerWorld w, BlockPos ground, int half, int height) {
        if (ground.getY() + height >= w.getTopYInclusive() || ground.getY() <= w.getBottomY() + 1) {
            return "Здесь слишком высоко или низко для постройки.";
        }
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                BlockPos g = ground.add(dx, 0, dz);
                if (!player.canModifyAt(w, g)) return "Эта территория защищена.";
                if (!w.getBlockState(g).isSideSolidFullSquare(w, g, Direction.UP)) {
                    return "Нужна ровная твёрдая площадка " + (half * 2 + 1) + "×" + (half * 2 + 1) + ".";
                }
                for (int y = 1; y <= height; y++) {
                    BlockPos p = g.up(y);
                    BlockState s = w.getBlockState(p);
                    if (!(s.isAir() || s.isReplaceable()) || !w.getFluidState(p).isEmpty()) {
                        return "Над площадкой должно быть свободное место (высота " + height + ").";
                    }
                }
            }
        }
        return null;
    }

    public static void openShop(ServerPlayerEntity player) {
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, pi, p) -> {
            ShopMenu m = new ShopMenu(id, pi, (ServerPlayerEntity) p);
            m.init();
            return m;
        }, Text.literal("Магазин QuestCraft")));
    }

    private static void set(ServerWorld w, BlockPos p, BlockState s) {
        w.setBlockState(p, s, Block.NOTIFY_ALL);
    }

    public static void buildHouse(ServerWorld w, BlockPos g) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                set(w, g.add(dx, 0, dz), Blocks.SPRUCE_PLANKS.getDefaultState());
                for (int y = 1; y <= 3; y++) {
                    BlockState s;
                    if (corner) s = Blocks.OAK_LOG.getDefaultState();
                    else if (edge) {
                        boolean door = dz == 3 && dx == 0 && y <= 2;
                        boolean window = y == 2 && ((Math.abs(dx) == 3 && dz == 0) || (dz == -3 && dx == 0));
                        s = door ? Blocks.AIR.getDefaultState() : window ? Blocks.GLASS_PANE.getDefaultState() : Blocks.OAK_PLANKS.getDefaultState();
                    } else s = Blocks.AIR.getDefaultState();
                    set(w, g.add(dx, y, dz), s);
                }
                set(w, g.add(dx, 4, dz), Blocks.OAK_PLANKS.getDefaultState());
            }
        }
        set(w, g.add(0, 3, 0), Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
        set(w, g.add(-2, 1, -2), Blocks.CRAFTING_TABLE.getDefaultState());
        set(w, g.add(2, 1, -2), Blocks.BOOKSHELF.getDefaultState());
    }

    public static void buildStall(ServerWorld w, BlockPos g) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                set(w, g.add(dx, 0, dz), Blocks.SPRUCE_PLANKS.getDefaultState());
                for (int y = 1; y <= 3; y++) {
                    set(w, g.add(dx, y, dz), corner ? Blocks.SPRUCE_FENCE.getDefaultState() : Blocks.AIR.getDefaultState());
                }
                set(w, g.add(dx, 4, dz), Blocks.SPRUCE_PLANKS.getDefaultState());
            }
        }
        set(w, g.add(-1, 1, 2), Blocks.BARREL.getDefaultState());
        set(w, g.add(0, 1, 2), Blocks.BARREL.getDefaultState());
        set(w, g.add(1, 1, 2), Blocks.BARREL.getDefaultState());
        set(w, g.add(0, 3, 0), Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
    }

    public static boolean summon(ServerPlayerEntity player, ServerWorld w, BlockPos ground, Type t) {
        String problem = checkSite(player, w, ground, t);
        if (problem != null) {
            player.sendMessage(Text.literal(problem), true);
            return false;
        }
        VillagerEntity npc = EntityType.VILLAGER.create(w, SpawnReason.COMMAND);
        if (npc == null) {
            player.sendMessage(Text.literal("Не удалось создать NPC."), true);
            return false;
        }
        if (t == Type.JAMAL) buildHouse(w, ground);
        else buildStall(w, ground);
        npc.setPosition(ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 0.5);
        npc.setYaw(0f);
        npc.setCustomName(Text.literal(t.displayName));
        npc.setCustomNameVisible(true);
        npc.setAiDisabled(true);
        npc.setInvulnerable(true);
        npc.setSilent(true);
        npc.setPersistent();
        npc.addCommandTag(t.tag);
        w.spawnEntity(npc);
        return true;
    }

    public static void open(ServerPlayerEntity player, Type t) {
        if (t == Type.JAMAL) {
            player.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, pi, p) -> {
                JamalMenu m = new JamalMenu(id, pi, (ServerPlayerEntity) p);
                m.init();
                return m;
            }, Text.literal("Джамал — задания")));
        } else {
            Merchant.ensureCycle();
            player.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, pi, p) -> {
                CherrikMenu m = new CherrikMenu(id, pi, (ServerPlayerEntity) p);
                m.init();
                return m;
            }, Text.literal("Черрик — скупка ресурсов")));
        }
    }
}

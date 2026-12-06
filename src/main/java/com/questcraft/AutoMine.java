package com.questcraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** AutoMineSystem: зона добычи стройматериалов (без руд), которая сама восстанавливается по таймеру. */
public final class AutoMine {
    private static final Random RNG = new Random();

    private AutoMine() {}

    private static List<Block> palette() {
        List<Block> list = new ArrayList<>();
        for (String id : Config.get().mineBlocks) {
            Identifier ident = Identifier.tryParse(id);
            if (ident != null && Registries.BLOCK.containsId(ident)) list.add(Registries.BLOCK.get(ident));
        }
        return list;
    }

    /** Создаёт шахту над выбранным блоком. null — успех, иначе причина отказа. */
    public static String place(ServerPlayerEntity player, ServerWorld w, BlockPos ground) {
        Config cfg = Config.get();
        int half = (cfg.mineSize - 1) / 2;
        String problem = Npcs.checkSite(player, w, ground, half, cfg.mineDepth);
        if (problem != null) return problem;
        Data.Mine m = new Data.Mine();
        m.dim = w.getRegistryKey().getValue().toString();
        m.x = ground.getX();
        m.y = ground.getY();
        m.z = ground.getZ();
        m.half = half;
        m.depth = cfg.mineDepth;
        m.last = System.currentTimeMillis();
        Data.state().mines.add(m);
        fill(w, m);
        return null;
    }

    /** Заполняет только пустые клетки зоны. Существующие блоки и предметы не трогаются — дублирования нет. */
    private static void fill(ServerWorld w, Data.Mine m) {
        List<Block> pal = palette();
        if (pal.isEmpty()) return;
        BlockPos g = new BlockPos(m.x, m.y, m.z);
        Box region = new Box(g.getX() - m.half, g.getY() + 1, g.getZ() - m.half,
                g.getX() + m.half + 1, g.getY() + m.depth + 1, g.getZ() + m.half + 1);
        List<LivingEntity> inside = w.getEntitiesByClass(LivingEntity.class, region, e -> true);
        for (int dx = -m.half; dx <= m.half; dx++) {
            for (int dz = -m.half; dz <= m.half; dz++) {
                for (int y = 1; y <= m.depth; y++) {
                    BlockPos p = g.add(dx, y, dz);
                    BlockState cur = w.getBlockState(p);
                    if (!cur.isAir()) continue;
                    Box cell = new Box(p);
                    boolean occupied = false;
                    for (LivingEntity e : inside) {
                        if (e.getBoundingBox().intersects(cell)) {
                            occupied = true;
                            break;
                        }
                    }
                    if (occupied) continue; // не замуровываем игроков и мобов
                    w.setBlockState(p, pal.get(RNG.nextInt(pal.size())).getDefaultState(), Block.NOTIFY_ALL);
                }
            }
        }
    }

    private static boolean loaded(ServerWorld w, Data.Mine m) {
        int minCx = (m.x - m.half) >> 4, maxCx = (m.x + m.half) >> 4;
        int minCz = (m.z - m.half) >> 4, maxCz = (m.z + m.half) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!w.getChunkManager().isChunkLoaded(cx, cz)) return false;
            }
        }
        return true;
    }

    public static void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        long period = Config.get().mineRefreshMinutes * 60_000L;
        for (Data.Mine m : Data.state().mines) {
            if (m.last > now) m.last = now;
            if (now - m.last < period) continue;
            ServerWorld w = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(m.dim)));
            if (w == null || !loaded(w, m)) continue;
            fill(w, m);
            m.last = now;
        }
    }
}

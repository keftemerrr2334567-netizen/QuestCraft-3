package com.questcraft;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

/** Подсчёт и изъятие предметов из основного инвентаря игрока. */
public final class Inv {
    private Inv() {}

    public static int count(ServerPlayerEntity player, Item item) {
        PlayerInventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < PlayerInventory.MAIN_SIZE; i++) {
            ItemStack s = inv.getStack(i);
            if (s.isOf(item)) total += s.getCount();
        }
        return total;
    }

    /** Забирает ровно amount предметов или ничего, если их не хватает. */
    public static boolean remove(ServerPlayerEntity player, Item item, int amount) {
        if (amount <= 0 || count(player, item) < amount) return false;
        PlayerInventory inv = player.getInventory();
        int left = amount;
        for (int i = 0; i < PlayerInventory.MAIN_SIZE && left > 0; i++) {
            ItemStack s = inv.getStack(i);
            if (s.isOf(item)) {
                int take = Math.min(left, s.getCount());
                s.decrement(take);
                left -= take;
            }
        }
        inv.markDirty();
        return left == 0;
    }
}

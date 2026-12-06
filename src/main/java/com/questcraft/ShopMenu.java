package com.questcraft;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/** Магазин кастомных предметов и улучшений, оплата общей валютой. */
public class ShopMenu extends QcMenu {
    public ShopMenu(int syncId, PlayerInventory pi, ServerPlayerEntity player) {
        super(syncId, pi, new SimpleInventory(27), player);
    }

    @Override
    protected void refresh() {
        inv.clear();
        List<Config.ShopEntry> shop = Config.get().shop;
        long bal = Currency.balance(player.getUuid());
        for (int i = 0; i < shop.size() && i < 18; i++) {
            Config.ShopEntry e = shop.get(i);
            boolean upgrade = "upgrade".equals(e.kind);
            Item icon = upgrade ? Items.ENCHANTED_BOOK : Config.itemOf(e.item);
            if (icon == null) continue;
            List<String> lore = new ArrayList<>();
            if (e.description != null && !e.description.isEmpty()) lore.add(e.description);
            lore.add("Цена: " + e.price + " монет");
            lore.add(bal >= e.price ? "Клик — купить" : "Не хватает монет");
            inv.setStack(i, icon(icon, e.count, e.title, bal >= e.price ? Formatting.GREEN : Formatting.RED, lore));
        }
        inv.setStack(26, balanceIcon());
    }

    @Override
    protected void click(int slot) {
        List<Config.ShopEntry> shop = Config.get().shop;
        if (slot < 0 || slot >= shop.size() || slot >= 18) return;
        Config.ShopEntry e = shop.get(slot);

        if ("upgrade".equals(e.kind)) {
            ItemStack hand = player.getMainHandStack();
            if (hand.isEmpty() || hand.getCount() != 1) {
                say("Возьмите предмет в основную руку (один предмет).", Formatting.RED);
                return;
            }
            if (!Enchants.canApply(hand, e.enchant)) {
                say("Это улучшение не подходит к предмету в руке.", Formatting.RED);
                return;
            }
            if (!Currency.take(player.getUuid(), e.price)) {
                say("Недостаточно монет.", Formatting.RED);
                return;
            }
            Enchants.apply(hand, e.enchant, e.level);
            say("Улучшение «" + e.title + "» применено.", Formatting.GREEN);
            return;
        }

        Item item = Config.itemOf(e.item);
        if (item == null) return;
        if (!Currency.take(player.getUuid(), e.price)) {
            say("Недостаточно монет.", Formatting.RED);
            return;
        }
        ItemStack stack = new ItemStack(item, Math.max(1, Math.min(e.count, item.getMaxCount())));
        if (e.enchant != null) Enchants.apply(stack, e.enchant, e.level);
        player.getInventory().offerOrDrop(stack);
        say("Куплено: " + e.title + " за " + e.price + " монет.", Formatting.GREEN);
    }
}

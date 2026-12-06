package com.questcraft;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/** Меню продажи ресурсов Черрику. */
public class CherrikMenu extends QcMenu {
    public CherrikMenu(int syncId, PlayerInventory pi, ServerPlayerEntity player) {
        super(syncId, pi, new SimpleInventory(27), player);
    }

    @Override
    protected void refresh() {
        inv.clear();
        Merchant.ensureCycle();
        Data.PlayerData pd = Data.get(player.getUuid());
        Merchant.syncPlayerCycle(pd);
        List<Integer> active = Data.state().activeOffers;
        List<Config.Offer> pool = Config.get().cherrikPool;
        for (int i = 0; i < active.size() && i < 9; i++) {
            Config.Offer o = pool.get(active.get(i));
            Item item = Config.itemOf(o.item);
            if (item == null) continue;
            int sold = pd.sold.getOrDefault(String.valueOf(active.get(i)), 0);
            int have = Inv.count(player, item);
            List<String> lore = new ArrayList<>();
            lore.add("Скупаю: " + o.amount + " шт. за " + o.price + " монет");
            lore.add("Продано вами: " + sold + "/" + o.limit);
            lore.add("У вас: " + have);
            lore.add(sold >= o.limit ? "Лимит исчерпан до обновления" : have >= o.amount ? "Клик — продать" : "Не хватает предметов");
            inv.setStack(9 + i, icon(item, o.amount, o.price + " монет", sold >= o.limit ? Formatting.RED : Formatting.GREEN, lore));
        }
        long mins = (Merchant.millisLeft() + 59_999) / 60_000;
        inv.setStack(4, icon(net.minecraft.item.Items.CLOCK, 1, "Обновление запросов через " + mins + " мин.",
                Formatting.AQUA, List.of("Список запросов и лимиты сбрасываются по таймеру")));
        inv.setStack(25, icon(net.minecraft.item.Items.CHEST, 1, "Магазин", Formatting.AQUA,
                List.of("Купить катану, зачарования и улучшения")));
        inv.setStack(26, balanceIcon());
    }

    @Override
    protected void click(int slot) {
        if (slot == 25) {
            Npcs.openShop(player);
            return;
        }
        int idx = slot - 9;
        List<Integer> active = Data.state().activeOffers;
        if (idx < 0 || idx >= active.size() || idx >= 9) return;
        Merchant.ensureCycle();
        active = Data.state().activeOffers;
        if (idx >= active.size()) return;
        Config.Offer o = Config.get().cherrikPool.get(active.get(idx));
        Item item = Config.itemOf(o.item);
        if (item == null) return;
        Data.PlayerData pd = Data.get(player.getUuid());
        Merchant.syncPlayerCycle(pd);
        String key = String.valueOf(active.get(idx));
        int sold = pd.sold.getOrDefault(key, 0);
        if (sold >= o.limit) {
            say("Лимит продаж по этому запросу исчерпан.", Formatting.RED);
            return;
        }
        // Предметы изымаются первыми; монеты начисляются только после успешного изъятия.
        if (!Inv.remove(player, item, o.amount)) {
            say("Не хватает предметов для продажи.", Formatting.RED);
            return;
        }
        pd.sold.put(key, sold + 1);
        Currency.add(player.getUuid(), o.price);
        say("Продано " + o.amount + " шт. за " + o.price + " монет.", Formatting.GREEN);
    }
}

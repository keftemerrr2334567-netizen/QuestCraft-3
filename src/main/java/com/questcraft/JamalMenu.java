package com.questcraft;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** QuestSystem: меню заданий Джамала (сдача предметов и убийство мобов). */
public class JamalMenu extends QcMenu {
    public JamalMenu(int syncId, PlayerInventory pi, ServerPlayerEntity player) {
        super(syncId, pi, new SimpleInventory(27), player);
    }

    private static String mobName(String id) {
        Identifier ident = Identifier.tryParse(id);
        if (ident == null || !Registries.ENTITY_TYPE.containsId(ident)) return id;
        return Registries.ENTITY_TYPE.get(ident).getName().getString();
    }

    @Override
    protected void refresh() {
        inv.clear();
        Data.PlayerData pd = Data.get(player.getUuid());
        List<Config.Quest> quests = Config.get().quests;
        for (int i = 0; i < quests.size() && i < 18; i++) {
            Config.Quest q = quests.get(i);
            boolean done = pd.completed.contains(q.id);
            List<String> lore = new ArrayList<>();
            lore.add(q.description == null ? "" : q.description);

            Item icon;
            boolean ready;
            if (q.isKill()) {
                int progress = Math.min(q.killAmount, pd.killProgress.getOrDefault(q.id, 0));
                lore.add("Убить: " + q.killAmount + " × " + mobName(q.killType) + " (прогресс: " + progress + "/" + q.killAmount + ")");
                icon = Items.IRON_SWORD;
                ready = progress >= q.killAmount;
            } else {
                Item item = Config.itemOf(q.item);
                if (item == null) continue;
                int have = Inv.count(player, item);
                lore.add("Нужно: " + q.amount + " шт. (у вас: " + have + ")");
                icon = item;
                ready = have >= q.amount;
            }
            lore.add("Награда: " + q.coins + " монет");
            if (q.elytraShulker) lore.add("Бонус: шалкер с элитрами и ценностями");
            else if (q.bonusItem != null && q.bonusCount > 0) lore.add("Бонус: " + q.bonusCount + " × " + q.bonusItem);

            if (done && q.oneTime) {
                lore.add("Выполнено — награда уже получена");
                inv.setStack(i, icon(Items.LIME_STAINED_GLASS_PANE, 1, "✔ " + q.title, Formatting.GREEN, lore));
            } else {
                lore.add(ready ? "Клик — сдать задание" : "Задание ещё не выполнено");
                inv.setStack(i, icon(icon, q.isKill() ? 1 : q.amount, q.title, ready ? Formatting.YELLOW : Formatting.WHITE, lore));
            }
        }
        inv.setStack(25, icon(Items.CHEST, 1, "Магазин", Formatting.AQUA, List.of("Купить катану, зачарования и улучшения")));
        inv.setStack(26, balanceIcon());
    }

    @Override
    protected void click(int slot) {
        if (slot == 25) {
            Npcs.openShop(player);
            return;
        }
        List<Config.Quest> quests = Config.get().quests;
        if (slot < 0 || slot >= quests.size() || slot >= 18) return;
        Config.Quest q = quests.get(slot);
        Data.PlayerData pd = Data.get(player.getUuid());
        if (q.oneTime && pd.completed.contains(q.id)) {
            say("Это задание уже выполнено.", Formatting.RED);
            return;
        }
        // Сначала проверяем/изымаем условие (атомарно), только потом выдаём награду.
        if (q.isKill()) {
            if (pd.killProgress.getOrDefault(q.id, 0) < q.killAmount) {
                say("Вы ещё не победили нужное число мобов.", Formatting.RED);
                return;
            }
            pd.killProgress.put(q.id, 0);
        } else {
            Item item = Config.itemOf(q.item);
            if (item == null) return;
            if (!Inv.remove(player, item, q.amount)) {
                say("Не хватает предметов для задания «" + q.title + "».", Formatting.RED);
                return;
            }
        }
        pd.completed.add(q.id);
        pd.questsDone++;
        Currency.add(player.getUuid(), q.coins);
        if (q.elytraShulker) {
            ItemStack shulker = new ItemStack(Items.PURPLE_SHULKER_BOX);
            List<ItemStack> content = List.of(
                    new ItemStack(Items.ELYTRA),
                    new ItemStack(Items.DIAMOND, 8),
                    new ItemStack(Items.FIREWORK_ROCKET, 32),
                    new ItemStack(Items.GOLDEN_APPLE, 4));
            shulker.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(content));
            player.getInventory().offerOrDrop(shulker);
        }
        Item bonus = Config.itemOf(q.bonusItem);
        if (bonus != null && q.bonusCount > 0) {
            player.getInventory().offerOrDrop(new ItemStack(bonus, Math.min(q.bonusCount, bonus.getMaxCount())));
        }
        say("Задание «" + q.title + "» выполнено! +" + q.coins + " монет.", Formatting.GREEN);
    }
}

package com.questcraft;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/** Серверное меню-«сундук» без клиентского кода: клики по слотам обрабатываются только сервером. */
public abstract class QcMenu extends GenericContainerScreenHandler {
    protected final ServerPlayerEntity player;
    protected final SimpleInventory inv;

    protected QcMenu(int syncId, PlayerInventory playerInv, SimpleInventory inv, ServerPlayerEntity player) {
        super(ScreenHandlerType.GENERIC_9X3, syncId, playerInv, inv, 3);
        this.inv = inv;
        this.player = player;
    }

    protected abstract void refresh();

    protected abstract void click(int slot);

    public void init() {
        refresh();
        sendContentUpdates();
    }

    @Override
    public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity p) {
        // Все прочие действия (перетаскивание, shift-клик, горячие клавиши) намеренно игнорируются.
        if (actionType == SlotActionType.PICKUP && slotIndex >= 0 && slotIndex < 27) {
            click(slotIndex);
            refresh();
            sendContentUpdates();
        }
    }

    @Override
    public ItemStack quickMove(PlayerEntity p, int slot) {
        return ItemStack.EMPTY;
    }

    public static ItemStack icon(Item item, int count, String name, Formatting color, List<String> lore) {
        ItemStack st = new ItemStack(item, Math.max(1, Math.min(count, 64)));
        st.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name).styled(s -> s.withItalic(false).withColor(color)));
        List<Text> lines = new ArrayList<>();
        for (String l : lore) {
            lines.add(Text.literal(l).styled(s -> s.withItalic(false).withColor(Formatting.GRAY)));
        }
        st.set(DataComponentTypes.LORE, new LoreComponent(lines));
        return st;
    }

    protected ItemStack balanceIcon() {
        return icon(net.minecraft.item.Items.GOLD_INGOT, 1, "Баланс: " + Currency.balance(player.getUuid()) + " монет",
                Formatting.GOLD, List.of("Единый баланс для всех NPC QuestCraft"));
    }

    protected void say(String msg, Formatting color) {
        player.sendMessage(Text.literal(msg).formatted(color), false);
    }
}

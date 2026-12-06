package com.questcraft;

import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Direction;

/** Яйцо призыва NPC вместе с постройкой. */
public class SummonEggItem extends Item {
    private final Npcs.Type type;

    public SummonEggItem(Settings settings, Npcs.Type type) {
        super(settings);
        this.type = type;
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        if (ctx.getWorld().isClient()) return ActionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayerEntity player) || !(ctx.getWorld() instanceof ServerWorld world)) {
            return ActionResult.FAIL;
        }
        if (ctx.getSide() != Direction.UP) {
            player.sendMessage(Text.literal("Нажмите на верхнюю грань блока."), true);
            return ActionResult.FAIL;
        }
        if (!Npcs.summon(player, world, ctx.getBlockPos(), type)) return ActionResult.FAIL;
        if (!player.isCreative()) ctx.getStack().decrement(1);
        return ActionResult.SUCCESS;
    }
}

package com.questcraft;

import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Direction;

/** Яйцо автошахты: создаёт зону добычи стройматериалов. */
public class MineItem extends Item {
    public MineItem(Settings settings) {
        super(settings);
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
        String problem = AutoMine.place(player, world, ctx.getBlockPos());
        if (problem != null) {
            player.sendMessage(Text.literal(problem), true);
            return ActionResult.FAIL;
        }
        if (!player.isCreative()) ctx.getStack().decrement(1);
        return ActionResult.SUCCESS;
    }
}

package com.modtek.robotics;

import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Robo Trabalhador guardado. No chao, perto de um Terminal, ele acorda e lembra a ultima rota. */
public class WorkerRobotItem extends Item {
    public WorkerRobotItem() { super(new Properties().stacksTo(16)); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!(level instanceof ServerLevel sl) || !(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.sidedSuccess(level.isClientSide);
        BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
        AiTerminalBlockEntity t = WorkerRobots.nearestTerminal(sl, at, p);
        if (t == null) return refuse(p, "no_terminal", WorkerRobotEntity.SIGNAL);
        int max = Math.max(2, WorkerRobotEntity.crew(t.effectiveVersion().ordinal()));
        if (WorkerRobots.crew(sl, t.getBlockPos()).size() >= max) return refuse(p, "crew_full", max);
        WorkerRobotEntity w = ModEntities.WORKER_ROBOT.get().create(sl);
        if (w == null) return InteractionResult.FAIL;
        w.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, p.getYRot() + 180, 0);
        w.yBodyRot = w.yHeadRot = w.getYRot();
        if (!sl.noCollision(w)) return refuse(p, "no_space");
        ItemStack s = ctx.getItemInHand();
        if (s.hasCustomHoverName()) w.setCustomName(s.getHoverName());
        if (s.getTag() != null && s.getTag().contains("Route")) w.readRoute(s.getTag().getCompound("Route"));
        w.bind(p.getUUID(), t.getBlockPos());
        sl.addFreshEntity(w);
        com.modtek.core.ModSounds.play(sl, at, "build.place", .7f, 1.4f);
        WorkerRobots.say(p, "placed", t.networkName());
        if (!p.getAbilities().instabuild) s.shrink(1);
        return InteractionResult.CONSUME;
    }

    private static InteractionResult refuse(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable("message.modtek.worker." + key, args).withStyle(ChatFormatting.RED), true);
        return InteractionResult.FAIL;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.worker_robot").withStyle(ChatFormatting.AQUA));
        for (int i = 1; i <= 3; i++) tip.add(Component.translatable("tooltip.modtek.worker_robot." + i).withStyle(ChatFormatting.GRAY));
        if (s.getTag() != null && s.getTag().contains("Route")) tip.add(Component.translatable("tooltip.modtek.worker_robot.route").withStyle(ChatFormatting.GREEN));
    }
}

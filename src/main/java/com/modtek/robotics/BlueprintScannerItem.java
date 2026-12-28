package com.modtek.robotics;

import com.modtek.core.ModConfig;
import com.modtek.datacenter.DataNetwork;
import com.modtek.simulation.PlayerProjects;
import com.modtek.simulation.Simulation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * Scanner de Estrutura: clique marca o canto 1, agachar + clique marca o canto 2 (ate 32x32x32) e salva em Meus
 * Projetos. O espaco vem dos discos do Data-Center ao alcance. Renomear o scanner na bigorna da nome ao projeto;
 * agachar + clique no ar apaga o ultimo projeto do jogador.
 */
public class BlueprintScannerItem extends Item {
    public static final int MAX = 32;

    public BlueprintScannerItem() {
        super(new Properties().stacksTo(1));
    }

    private static void say(Player p, ChatFormatting color, String key, Object... args) {
        p.displayClientMessage(Component.translatable("message.modtek.scanner." + key, args).withStyle(color), true);
    }

    @Nonnull
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        BlockPos pos = ctx.getClickedPos();
        if (player == null) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        CompoundTag tag = ctx.getItemInHand().getOrCreateTag();
        if (!player.isShiftKeyDown()) {
            tag.putLong("Pos1", pos.asLong());
            say(player, ChatFormatting.AQUA, "corner1", pos.getX(), pos.getY(), pos.getZ());
            return InteractionResult.SUCCESS;
        }
        if (!tag.contains("Pos1")) {
            say(player, ChatFormatting.RED, "first");
            return InteractionResult.SUCCESS;
        }
        BlockPos a = BlockPos.of(tag.getLong("Pos1"));
        BlockPos min = new BlockPos(Math.min(a.getX(), pos.getX()), Math.min(a.getY(), pos.getY()), Math.min(a.getZ(), pos.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), pos.getX()), Math.max(a.getY(), pos.getY()), Math.max(a.getZ(), pos.getZ()));
        if (max.getX() - min.getX() >= MAX || max.getY() - min.getY() >= MAX || max.getZ() - min.getZ() >= MAX) {
            say(player, ChatFormatting.RED, "too_big", MAX);
            return InteractionResult.SUCCESS;
        }
        PlayerProjects projects = PlayerProjects.get(level.getServer());
        if (!player.isCreative()) {
            DataNetwork.Cluster c = DataNetwork.reachable(level, player.blockPosition());
            if (c == null) {
                say(player, ChatFormatting.RED, "no_network");
                return InteractionResult.SUCCESS;
            }
            long room = c.storageGb() / ModConfig.GB_PER_PROJECT.get();
            if (projects.size() >= room) {
                say(player, ChatFormatting.RED, "full", projects.size(), room);
                return InteractionResult.SUCCESS;
            }
        }
        ItemStack held = ctx.getItemInHand();
        Simulation sim = projects.scan(level, min, max, player.getUUID(), player.getGameProfile().getName(),
                held.hasCustomHoverName() ? held.getHoverName().getString() : "");
        if (sim == null) say(player, ChatFormatting.RED, "empty");
        else {
            say(player, ChatFormatting.GREEN, "saved", sim.name(), sim.blocks().size());
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.modtek.core.diary.Diary.event(sp, "project");
        }
        return InteractionResult.SUCCESS;
    }

    @Nonnull
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, @Nonnull InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(s);
        if (level instanceof ServerLevel sl) {
            String gone = PlayerProjects.get(sl.getServer()).removeLast(player.getUUID());
            if (gone == null) say(player, ChatFormatting.GRAY, "none");
            else say(player, ChatFormatting.GOLD, "removed", gone);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.blueprint_scanner").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.blueprint_scanner.use").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.modtek.blueprint_scanner.name").withStyle(ChatFormatting.DARK_GRAY));
    }
}

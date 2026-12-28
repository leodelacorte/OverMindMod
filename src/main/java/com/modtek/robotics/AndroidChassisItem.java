package com.modtek.robotics;

import java.util.List;
import javax.annotation.Nullable;

import com.modtek.ai.AiPersonality;
import com.modtek.core.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Chassi fisico de Androide Robotico. Pode ser implantado em standby e receber um Drive Neural
 * ou um Chip de Personalidade depois.
 */
public class AndroidChassisItem extends Item {
    public AndroidChassisItem() {
        super(new Properties().stacksTo(4));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!(level instanceof ServerLevel sl) || ctx.getPlayer() == null) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        Player player = ctx.getPlayer();
        BlockPos spawn = ctx.getClickedPos().relative(ctx.getClickedFace());
        AiAndroidEntity bot = ModEntities.AI_ANDROID.get().create(sl);
        if (bot == null) return InteractionResult.FAIL;
        bot.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, player.getYRot() + 180f, 0f);
        bot.applyIdentity("Unidade-01", 1, AiPersonality.ANALYST, AiPersonality.ANALYST.color, 0xFFAFF4FF, player.getUUID());
        bot.setEnergy(AiAndroidEntity.MAX_ENERGY / 2);
        sl.addFreshEntity(bot);
        com.modtek.core.ModSounds.play(sl, spawn, "build.place", 0.75f, 1.1f);
        player.displayClientMessage(Component.translatable("text.modtek.android_chassis_item.1")
                .withStyle(ChatFormatting.AQUA), true);
        if (!player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.android_chassis").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.android_chassis.use").withStyle(ChatFormatting.GRAY));
    }
}

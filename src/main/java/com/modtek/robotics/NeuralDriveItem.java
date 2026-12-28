package com.modtek.robotics;

import java.util.List;
import javax.annotation.Nullable;

import com.modtek.ai.AiPersonality;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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
 * Drive Neural portatil: baixa a identidade completa de uma IA (nome, versao, chip de personalidade e cores)
 * diretamente de um Terminal de IA e permite transferi-la para um Androide Robotico fisico.
 */
public class NeuralDriveItem extends Item {
    public NeuralDriveItem() {
        super(new Properties().stacksTo(1));
    }

    public static boolean hasAi(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean("HasAi");
    }

    public static void writeAi(ItemStack stack, String name, int version, AiPersonality personality, int primaryColor, int accentColor) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putBoolean("HasAi", true);
        tag.putString("AiName", name == null || name.isBlank() ? "OVERMIND IA" : name);
        tag.putInt("AiVersion", Math.max(1, Math.min(4, version)));
        tag.putString("Personality", (personality != null ? personality : AiPersonality.ANALYST).id);
        tag.putInt("PrimaryColor", primaryColor);
        tag.putInt("AccentColor", accentColor);
    }

    /** Bateria do androide recolhido: volta com a mesma carga, recolher nao recarrega. */
    public static void writeEnergy(ItemStack stack, int fe) {
        stack.getOrCreateTag().putInt("Energy", fe);
    }

    /** O que a IA aprendeu num androide vai junto no Drive. */
    public static void writeXp(ItemStack stack, int xp) {
        stack.getOrCreateTag().putInt("Xp", xp);
    }

    public static int xp(ItemStack stack) {
        return stack.getTag() != null ? stack.getTag().getInt("Xp") : 0;
    }

    public static int energy(ItemStack stack) {
        return stack.getTag() != null && stack.getTag().contains("Energy") ? stack.getTag().getInt("Energy") : AiAndroidEntity.MAX_ENERGY;
    }

    public static String aiName(ItemStack stack) {
        return stack.getTag() != null ? stack.getTag().getString("AiName") : "IA";
    }

    public static int aiVersion(ItemStack stack) {
        return stack.getTag() != null ? Math.max(1, stack.getTag().getInt("AiVersion")) : 1;
    }

    public static AiPersonality aiPersonality(ItemStack stack) {
        return stack.getTag() != null ? AiPersonality.byId(stack.getTag().getString("Personality")) : AiPersonality.ANALYST;
    }

    public static int primaryColor(ItemStack stack) {
        return stack.getTag() != null && stack.getTag().contains("PrimaryColor") ? stack.getTag().getInt("PrimaryColor") : aiPersonality(stack).color;
    }

    public static int accentColor(ItemStack stack) {
        return stack.getTag() != null && stack.getTag().contains("AccentColor") ? stack.getTag().getInt("AccentColor") : 0xFFAFF4FF;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();

        if (level.getBlockEntity(pos) instanceof AiTerminalBlockEntity term) {
            if (!level.isClientSide && player != null && !term.allows(player)) {
                player.displayClientMessage(com.modtek.ai.AiCommands.denied(), true);
            } else if (!level.isClientSide && term.effectiveVersion().ordinal() == 0) {
                if (player != null) player.displayClientMessage(Component.translatable("message.modtek.drive.untrained").withStyle(ChatFormatting.RED), true);
            } else if (!level.isClientSide) {
                var site = term.site();
                writeAi(stack, term.networkName(), term.effectiveVersion().ordinal(),
                        term.personality(), site.primaryColor(), site.accentColor());
                com.modtek.core.ModSounds.play(level, pos, "matter_synthesizer.done", 0.7f, 1.2f);
                if (player != null) {
                    player.displayClientMessage(Component.translatable("text.modtek.neural_drive_item.1", aiName(stack), aiVersion(stack), aiPersonality(stack).title())
                            .withStyle(aiPersonality(stack).chatColor), true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (hasAi(stack) && level instanceof ServerLevel sl && player != null) {
            BlockPos spawn = pos.relative(ctx.getClickedFace());
            AiAndroidEntity bot = ModEntities.AI_ANDROID.get().create(sl);
            if (bot != null) {
                bot.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, player.getYRot() + 180f, 0f);
                bot.applyIdentity(aiName(stack), aiVersion(stack), aiPersonality(stack), primaryColor(stack), accentColor(stack), player.getUUID());
                bot.setEnergy(energy(stack));
                bot.setXp(xp(stack));
                if (stack.getTag() != null) bot.mind().merge(stack.getTag().getCompound("Mind"));
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.modtek.core.diary.Diary.event(sp, "android");
                bot.setBuiltFromChassis(false);
                sl.addFreshEntity(bot);
                com.modtek.core.ModSounds.play(sl, spawn, "surgery.start", 0.7f, 1.25f);
                player.displayClientMessage(aiPersonality(stack).prefix().append(aiPersonality(stack).greeting(bot.aiName(), bot.aiVersion(), false))
                        .withStyle(aiPersonality(stack).chatColor), false);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                return InteractionResult.CONSUME;
            }
        }
        return super.useOn(ctx);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        if (!hasAi(stack)) {
            tip.add(Component.translatable("tooltip.modtek.neural_drive.empty").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("tooltip.modtek.neural_drive.copy").withStyle(ChatFormatting.AQUA));
        } else {
            AiPersonality p = aiPersonality(stack);
            tip.add(Component.literal(aiName(stack) + " v" + aiVersion(stack) + ".0 · ").append(p.title()).withStyle(p.chatColor));
            tip.add(Component.translatable("tooltip.modtek.neural_drive.deploy").withStyle(ChatFormatting.GRAY));
        }
    }
}

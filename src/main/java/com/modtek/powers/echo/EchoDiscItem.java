package com.modtek.powers.echo;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Disco de Cristal (Pilar 3): agachar + clique grava/para 30 s de voce; clique numa Bobina de Eco para tocar. */
public class EchoDiscItem extends Item {
    public EchoDiscItem() {
        super(new Item.Properties().stacksTo(1));
    }

    public static boolean recording(ItemStack s) {
        return s.getItem() instanceof EchoDiscItem && s.hasTag() && s.getTag().getBoolean("Rec");
    }

    public static EchoRecording recordingOf(ItemStack s) {
        return s.hasTag() && s.getTag().contains("Echo") ? EchoRecording.load(s.getTag().getCompound("Echo")) : new EchoRecording();
    }

    public static void store(ItemStack s, EchoRecording r) {
        s.getOrCreateTag().put("Echo", r.save());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!p.isShiftKeyDown()) return InteractionResultHolder.pass(s);
        if (!level.isClientSide) {
            boolean rec = !recording(s);
            s.getOrCreateTag().putBoolean("Rec", rec);
            if (rec) store(s, new EchoRecording());
            p.displayClientMessage(Component.translatable(rec ? "message.modtek.echo.rec" : "message.modtek.echo.stop",
                    recordingOf(s).frames.size() * EchoRecording.STEP / 20, recordingOf(s).actions.size())
                    .withStyle(rec ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA), true);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return recording(s);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        EchoRecording r = recordingOf(s);
        tip.add(Component.translatable(recording(s) ? "tooltip.modtek.echo.recording" : "tooltip.modtek.echo.disc",
                r.frames.size() * EchoRecording.STEP / 20, r.actions.size()).withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.translatable("tooltip.modtek.echo.help").withStyle(ChatFormatting.DARK_GRAY));
    }
}

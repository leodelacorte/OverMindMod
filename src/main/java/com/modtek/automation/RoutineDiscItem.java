package com.modtek.automation;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Disco de Rotina (Fase 2, treinamento por demonstracao v1). Agachar + clique no ar liga/desliga a gravacao;
 * enquanto grava, cada vez que o jogador tira ou poe itens num recipiente (bau, funil, maquina) vira um passo
 * ({@link RoutineRecorder}). Clicar num Braco Mecanico com o disco ensina a rotina; o braco repete em ciclo.
 */
public class RoutineDiscItem extends Item {
    public static final int MAX_STEPS = 16;

    /** Um passo: pegar ({@code take}) ou por itens num recipiente. */
    public record Step(boolean take, BlockPos pos, Item item, int count) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putBoolean("T", take);
            t.putLong("P", pos.asLong());
            t.putString("I", String.valueOf(ForgeRegistries.ITEMS.getKey(item)));
            t.putInt("C", count);
            return t;
        }

        static Step load(CompoundTag t) {
            Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(t.getString("I")));
            return new Step(t.getBoolean("T"), BlockPos.of(t.getLong("P")), it == null ? net.minecraft.world.item.Items.AIR : it, t.getInt("C"));
        }

        public Component describe() {
            return Component.translatable(take ? "tooltip.modtek.routine.take" : "tooltip.modtek.routine.put",
                    count, item.getDescription(), pos.getX(), pos.getY(), pos.getZ());
        }
    }

    public RoutineDiscItem() {
        super(new Item.Properties().stacksTo(1));
    }

    public static boolean recording(ItemStack s) {
        return s.getItem() instanceof RoutineDiscItem && s.hasTag() && s.getTag().getBoolean("Rec");
    }

    public static List<Step> steps(ItemStack s) {
        List<Step> l = new ArrayList<>();
        if (s.hasTag()) for (Tag t : s.getTag().getList("Steps", Tag.TAG_COMPOUND)) l.add(Step.load((CompoundTag) t));
        return l;
    }

    public static ListTag saveSteps(List<Step> steps) {
        ListTag l = new ListTag();
        steps.forEach(st -> l.add(st.save()));
        return l;
    }

    public static List<Step> loadSteps(ListTag l) {
        List<Step> out = new ArrayList<>();
        for (Tag t : l) out.add(Step.load((CompoundTag) t));
        return out;
    }

    /** Acrescenta um passo; junta com o anterior se for a mesma acao no mesmo lugar e item. */
    public static boolean addStep(ItemStack s, Step step) {
        List<Step> l = steps(s);
        if (!l.isEmpty()) {
            Step last = l.get(l.size() - 1);
            if (last.take() == step.take() && last.pos().equals(step.pos()) && last.item() == step.item()) {
                l.set(l.size() - 1, new Step(step.take(), step.pos(), step.item(), last.count() + step.count()));
                s.getOrCreateTag().put("Steps", saveSteps(l));
                return true;
            }
        }
        if (l.size() >= MAX_STEPS) return false;
        l.add(step);
        s.getOrCreateTag().put("Steps", saveSteps(l));
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(s);
        if (!level.isClientSide) {
            boolean rec = !recording(s);
            CompoundTag tag = s.getOrCreateTag();
            tag.putBoolean("Rec", rec);
            if (rec) tag.put("Steps", new ListTag());
            player.displayClientMessage(Component.translatable(rec ? "message.modtek.routine.start" : "message.modtek.routine.stop",
                    steps(s).size()).withStyle(rec ? ChatFormatting.RED : ChatFormatting.AQUA), true);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return recording(s);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        List<Step> l = steps(s);
        tip.add(Component.translatable(recording(s) ? "tooltip.modtek.routine.recording" : "tooltip.modtek.routine.steps", l.size(), MAX_STEPS)
                .withStyle(recording(s) ? ChatFormatting.RED : ChatFormatting.AQUA));
        for (int i = 0; i < Math.min(l.size(), 6); i++) tip.add(Component.literal((i + 1) + ". ").append(l.get(i).describe()).withStyle(ChatFormatting.GRAY));
        if (l.size() > 6) tip.add(Component.literal("…").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("tooltip.modtek.routine.help").withStyle(ChatFormatting.DARK_GRAY));
    }
}

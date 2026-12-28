package com.modtek.powers.photonic;

import com.modtek.core.ModNetwork;
import com.modtek.surgery.ImplantData;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Manopla Prismatica (Fotonica, campo). Precisa do Chip Fotonico ativo. Clique: tece a forma do modo; agachar +
 * clique: troca o modo. Custo: {@value #COST_PER_BLOCK} de Sinal por bloco. Duracao e alcance crescem com a
 * calibracao do chip (cirurgia da Fase 4).
 */
public class PrismGauntletItem extends Item {
    public static final int COST_PER_BLOCK = 25;
    public static final String[] MODES = {"bridge", "wall", "platform", "spikes", "stairs", "dome"};

    public PrismGauntletItem() {
        super(new Item.Properties().stacksTo(1));
    }

    public static int mode(ItemStack s) {
        return s.hasTag() ? Math.floorMod(s.getTag().getInt("Mode"), MODES.length) : 0;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(s);
        ServerPlayer sp = (ServerPlayer) player;
        if (player.isShiftKeyDown()) {
            int m = (mode(s) + 1) % MODES.length;
            s.getOrCreateTag().putInt("Mode", m);
            sp.displayClientMessage(Component.translatable("item.modtek.prism_gauntlet.mode." + MODES[m]).withStyle(ChatFormatting.GOLD), true);
            return InteractionResultHolder.success(s);
        }
        if (!PlayerImplants.isEnabled(sp, ImplantType.PHOTONIC)) {
            sp.displayClientMessage(Component.translatable("message.modtek.gauntlet.no_chip").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(s);
        }
        float calib = PlayerImplants.calibration(sp, ImplantType.PHOTONIC) / 100f;
        List<BlockPos> shape = shape(level, sp, mode(s), calib);
        if (shape.isEmpty()) return InteractionResultHolder.fail(s);
        ImplantData d = PlayerImplants.data(sp);
        int cost = shape.size() * COST_PER_BLOCK;
        if (!sp.isCreative() && !d.useSignal(cost)) {
            sp.displayClientMessage(Component.translatable("message.modtek.gauntlet.no_signal", d.signal(), cost).withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(s);
        }
        int ticks = Math.round(200 * (0.6f + calib));                  // 8 a 32 s
        SolidLightBlock.Kind kind = mode(s) == 3 ? SolidLightBlock.Kind.SPIKE : SolidLightBlock.Kind.SOLID;
        for (BlockPos p : shape) SolidLightBlock.weave(level, p, kind, ticks, sp.getUUID());
        level.playSound(null, sp.blockPosition(), com.modtek.core.ModSounds.get("photonic.weave"), SoundSource.PLAYERS, 0.8f, 1f);
        sp.getCooldowns().addCooldown(this, 10);
        ModNetwork.sendTo(sp, ModNetwork.SyncImplantsPacket.of(sp));
        return InteractionResultHolder.success(s);
    }

    /** Forma do modo, em blocos do mundo. */
    public static List<BlockPos> shape(Level level, Player p, int mode, float calib) {
        List<BlockPos> out = new ArrayList<>();
        Direction f = p.getDirection();
        BlockPos feet = p.blockPosition();
        switch (mode) {
            case 0 -> {                                                    // ponte: em frente, no nivel do chao
                int len = 6 + Math.round(calib * 6);
                for (int i = 1; i <= len; i++) out.add(feet.below().relative(f, i));
            }
            case 1 -> {                                                    // parede 3x3 a 3 blocos
                BlockPos c = feet.relative(f, 3);
                Direction side = f.getClockWise();
                for (int a = -1; a <= 1; a++) for (int y = 0; y < 3; y++) out.add(c.relative(side, a).above(y));
            }
            case 2 -> {                                                    // plataforma 3x3 sob os pes
                for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) out.add(feet.below().offset(a, 0, b));
            }
            case 4 -> {                                                    // escada: sobe 1 a cada bloco a frente
                int len = 5 + Math.round(calib * 5);
                for (int i = 1; i <= len; i++) out.add(feet.relative(f, i).above(i - 1));
            }
            case 5 -> {                                                    // domo: casca de raio 2 em volta
                for (BlockPos q : BlockPos.betweenClosed(feet.offset(-2, 0, -2), feet.offset(2, 2, 2))) {
                    if (Math.max(Math.abs(q.getX() - feet.getX()), Math.abs(q.getZ() - feet.getZ())) == 2 || q.getY() == feet.getY() + 2) {
                        out.add(q.immutable());
                    }
                }
            }
            default -> {                                                   // espinhos 3x3 onde a mira bate
                Vec3 eye = p.getEyePosition();
                BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(16 + calib * 8)),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                if (hit.getType() != HitResult.Type.BLOCK) return out;
                BlockPos c = hit.getBlockPos().relative(hit.getDirection());
                for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) out.add(c.offset(a, 0, b));
            }
        }
        out.removeIf(pos -> !level.getBlockState(pos).canBeReplaced() || pos.equals(feet) || pos.equals(feet.above()));
        return out;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.modtek.prism_gauntlet.mode." + MODES[mode(s)]).withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("tooltip.modtek.prism_gauntlet", COST_PER_BLOCK).withStyle(ChatFormatting.GRAY));
    }
}

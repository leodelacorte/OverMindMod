package com.modtek.powers.echo;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.core.ModParticles;
import com.modtek.surgery.ImplantData;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Carretel Pessoal (Pilar 3, campo). Precisa do Chip de Eco. Agachar + clique: troca o modo.
 * IMPACTO: clique arma; o proximo golpe/queda forte tem ate 60% (x calibracao) absorvido e GUARDADO; clique de novo
 * solta a forca guardada como impulso na direcao do olhar (nao e dash gratis: so com impacto guardado).
 * MARCO: clique grava um ponto; clique de novo volta a ele uma vez (custo alto).
 */
public class EchoReelItem extends Item {
    public static final String[] MODES = {"impact", "mark", "burst"};
    private static final int ARM_COST = 300, MARK_COST = 300, RETURN_COST = 3000;

    public EchoReelItem() {
        super(new Item.Properties().stacksTo(1));
    }

    public static int mode(ItemStack s) {
        return s.hasTag() ? Math.floorMod(s.getTag().getInt("Mode"), MODES.length) : 0;
    }

    /** A onda so acerta ameacas e rivais de PvP: nunca bichos de estimacao, aldeoes ou animais. */
    static boolean hits(ServerPlayer sp, net.minecraft.world.entity.LivingEntity e) {
        if (e == sp || e.isAlliedTo(sp)) return false;
        if (e instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwnerUUID() != null) return false;
        if (e instanceof Player other) return sp.canHarmPlayer(other);
        return e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == sp;
    }

    private static boolean pay(ServerPlayer p, int cost) {
        ImplantData d = PlayerImplants.data(p);
        if (!p.isCreative() && !d.useSignal(cost)) {
            p.displayClientMessage(Component.translatable("message.modtek.gauntlet.no_signal", d.signal(), cost).withStyle(ChatFormatting.RED), true);
            return false;
        }
        ModNetwork.sendTo(p, ModNetwork.SyncImplantsPacket.of(p));
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(s);
        ServerPlayer sp = (ServerPlayer) player;
        if (player.isShiftKeyDown()) {
            int m = (mode(s) + 1) % MODES.length;
            s.getOrCreateTag().putInt("Mode", m);
            sp.displayClientMessage(Component.translatable("item.modtek.echo_reel.mode." + MODES[m]).withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return InteractionResultHolder.success(s);
        }
        if (!PlayerImplants.isEnabled(sp, ImplantType.ECHO)) {
            sp.displayClientMessage(Component.translatable("message.modtek.reel.no_chip").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(s);
        }
        CompoundTag pd = sp.getPersistentData();
        if (mode(s) == 0) {
            float stored = pd.getFloat("ModTekImpact");
            if (stored > 0) {                                                   // solta
                Vec3 look = sp.getLookAngle();
                double force = Math.min(2.6, 0.5 + stored / 6.0);
                sp.setDeltaMovement(look.scale(force).add(0, 0.25, 0));
                sp.hurtMarked = true;
                sp.fallDistance = 0;
                pd.putFloat("ModTekImpact", 0);
                level.playSound(null, sp.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8f, 1.4f);
                ((ServerLevel) level).sendParticles(ModParticles.DATA_PIXEL.get(), sp.getX(), sp.getY() + 1, sp.getZ(), 20, .4, .6, .4, 0.05);
            } else if (pay(sp, ARM_COST)) {                                     // arma
                pd.putBoolean("ModTekImpactArmed", true);
                sp.displayClientMessage(Component.translatable("message.modtek.reel.armed").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
        } else if (mode(s) == 2) {                                              // pulso: a forca guardada vira onda
            float stored = pd.getFloat("ModTekImpact");
            if (stored <= 0) {
                sp.displayClientMessage(Component.translatable("message.modtek.reel.empty").withStyle(ChatFormatting.GRAY), true);
            } else {
                var area = new net.minecraft.world.phys.AABB(sp.blockPosition()).inflate(6);
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, area, e -> hits(sp, e))) {
                    Vec3 d = e.position().subtract(sp.position()).normalize();
                    e.hurt(level.damageSources().playerAttack(sp), Math.min(16f, stored * 0.6f));
                    e.knockback(1.4, -d.x, -d.z);
                }
                pd.putFloat("ModTekImpact", 0);
                level.playSound(null, sp.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.6f, 1.3f);
                ((ServerLevel) level).sendParticles(ModParticles.DATA_PIXEL.get(), sp.getX(), sp.getY() + 1, sp.getZ(), 60, 2.5, .8, 2.5, 0.1);
            }
        } else {
            if (!pd.contains("ModTekMarkPos")) {
                if (pay(sp, MARK_COST)) {
                    pd.putLong("ModTekMarkPos", sp.blockPosition().asLong());
                    pd.putString("ModTekMarkDim", level.dimension().location().toString());
                    sp.displayClientMessage(Component.translatable("message.modtek.reel.marked").withStyle(ChatFormatting.LIGHT_PURPLE), true);
                }
            } else if (!pd.getString("ModTekMarkDim").equals(level.dimension().location().toString())) {
                sp.displayClientMessage(Component.translatable("message.modtek.reel.other_dim").withStyle(ChatFormatting.RED), true);
            } else if (pay(sp, RETURN_COST)) {
                BlockPos m = BlockPos.of(pd.getLong("ModTekMarkPos"));
                ((ServerLevel) level).sendParticles(ModParticles.DATA_PIXEL.get(), sp.getX(), sp.getY() + 1, sp.getZ(), 30, .4, .8, .4, 0.02);
                sp.teleportTo(m.getX() + .5, m.getY(), m.getZ() + .5);
                sp.fallDistance = 0;
                pd.remove("ModTekMarkPos");
                level.playSound(null, m, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.7f);
            }
        }
        sp.getCooldowns().addCooldown(this, 20);
        return InteractionResultHolder.success(s);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.modtek.echo_reel.mode." + MODES[mode(s)]).withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.translatable("tooltip.modtek.echo_reel").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Impacto armado: absorve parte do proximo golpe/queda forte (>= 4) e guarda. */
    @Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onHurt(LivingHurtEvent e) {
            if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() < 4) return;
            CompoundTag pd = p.getPersistentData();
            if (!pd.getBoolean("ModTekImpactArmed") || !PlayerImplants.isEnabled(p, ImplantType.ECHO)) return;
            float frac = 0.6f * PlayerImplants.calibration(p, ImplantType.ECHO) / 100f;
            float kept = e.getAmount() * frac;
            e.setAmount(e.getAmount() - kept);
            pd.putBoolean("ModTekImpactArmed", false);
            pd.putFloat("ModTekImpact", Math.min(40f, pd.getFloat("ModTekImpact") + kept));
            p.displayClientMessage(Component.translatable("message.modtek.reel.stored", Math.round(kept)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
    }
}

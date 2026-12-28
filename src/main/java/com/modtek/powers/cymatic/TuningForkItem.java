package com.modtek.powers.cymatic;

import com.modtek.core.ModNetwork;
import com.modtek.core.ModParticles;
import com.modtek.surgery.ImplantData;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Diapasao Portatil (Pilar 2, campo). Precisa do Chip Cimatico. Agachar + clique num bloco/mob: AFINA (copia a
 * frequencia). Agachar + clique no ar: troca o modo. Modos: ESCANEAR (revela blocos da frequencia atraves da pedra),
 * SOLTAR (desprende os blocos sintonizados em volta do ponto, sem quebrar a pedra), ONDA (anel que empurra/atordoa
 * forte so os mobs da frequencia), CONTRA (por 8 s, ataques de mobs da frequencia causam 20% do dano).
 */
public class TuningForkItem extends Item {
    public static final String[] MODES = {"scan", "loosen", "wave", "counter", "pull"};
    private static final int[] COST = {400, 150, 800, 1200, 500};

    public TuningForkItem() {
        super(new Item.Properties().stacksTo(1));
    }

    public static int mode(ItemStack s) {
        return s.hasTag() ? Math.floorMod(s.getTag().getInt("Mode"), MODES.length) : 0;
    }

    public static int freq(ItemStack s) {
        return s.hasTag() ? s.getTag().getInt("Hz") : 0;
    }

    private static void tune(ItemStack s, int hz, Component what, Player p) {
        s.getOrCreateTag().putInt("Hz", hz);
        s.getTag().putString("What", what.getString());
        p.displayClientMessage(Component.translatable("message.modtek.fork.tuned", what, Resonance.label(hz)).withStyle(ChatFormatting.AQUA), true);
        var ring = com.modtek.core.ModSounds.get("resonant_bell.ring");
        if (ring != null) p.level().playSound(null, p.blockPosition(), ring, SoundSource.PLAYERS, 0.9f, 0.55f + hz / 1000f);
    }

    private static boolean ready(ServerPlayer p, ItemStack s, int cost) {
        if (!PlayerImplants.isEnabled(p, ImplantType.CYMATIC)) {
            p.displayClientMessage(Component.translatable("message.modtek.fork.no_chip").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (freq(s) == 0) {
            p.displayClientMessage(Component.translatable("message.modtek.fork.untuned").withStyle(ChatFormatting.RED), true);
            return false;
        }
        ImplantData d = PlayerImplants.data(p);
        if (!p.isCreative() && !d.useSignal(cost)) {
            p.displayClientMessage(Component.translatable("message.modtek.gauntlet.no_signal", d.signal(), cost).withStyle(ChatFormatting.RED), true);
            return false;
        }
        ModNetwork.sendTo(p, ModNetwork.SyncImplantsPacket.of(p));
        p.getCooldowns().addCooldown(s.getItem(), 15);
        return true;
    }

    private static float calib(Player p) {
        return PlayerImplants.calibration(p, ImplantType.CYMATIC) / 100f;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player p = ctx.getPlayer();
        if (p == null || ctx.getLevel().isClientSide) return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        ItemStack s = ctx.getItemInHand();
        BlockState st = ctx.getLevel().getBlockState(ctx.getClickedPos());
        if (p.isShiftKeyDown()) {
            tune(s, Resonance.of(st.getBlock()), st.getBlock().getName(), p);
            return InteractionResult.SUCCESS;
        }
        if (mode(s) == 1) {
            loosen((ServerPlayer) p, s, ctx.getClickedPos());
            return InteractionResult.SUCCESS;
        }
        use(ctx.getLevel(), p, ctx.getHand());
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack s, Player p, LivingEntity target, InteractionHand hand) {
        if (!p.level().isClientSide && p.isShiftKeyDown()) {
            tune(p.getItemInHand(hand), Resonance.of(target.getType()), target.getType().getDescription(), p);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(s);
        ServerPlayer sp = (ServerPlayer) player;
        if (player.isShiftKeyDown()) {
            int m = (mode(s) + 1) % MODES.length;
            s.getOrCreateTag().putInt("Mode", m);
            sp.displayClientMessage(Component.translatable("item.modtek.tuning_fork.mode." + MODES[m]).withStyle(ChatFormatting.AQUA), true);
            return InteractionResultHolder.success(s);
        }
        switch (mode(s)) {
            case 0 -> scan(sp, s);
            case 2 -> wave(sp, s);
            case 3 -> counter(sp, s);
            case 4 -> pull(sp, s);
            default -> sp.displayClientMessage(Component.translatable("message.modtek.fork.loosen_hint").withStyle(ChatFormatting.GRAY), true);
        }
        return InteractionResultHolder.success(s);
    }

    private static void scan(ServerPlayer p, ItemStack s) {
        if (!ready(p, s, COST[0])) return;
        int r = 8 + Math.round(8 * calib(p)), hz = freq(s);
        List<BlockPos> hits = new ArrayList<>();
        BlockPos c = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            BlockState st = p.level().getBlockState(q);
            if (!st.isAir() && Resonance.of(st.getBlock()) == hz) {
                hits.add(q.immutable());
                if (hits.size() >= 256) break;
            }
        }
        ModNetwork.sendTo(p, new ModNetwork.ResonanceScanPacket(hits));
        var chime = com.modtek.core.ModSounds.get("resonant_bell.ring");
        if (chime != null) p.level().playSound(null, c, chime, SoundSource.PLAYERS, 1.0f, 0.65f + hz / 1000f);
        p.displayClientMessage(Component.translatable("message.modtek.fork.scan", hits.size(), r).withStyle(ChatFormatting.AQUA), true);
    }

    private static void loosen(ServerPlayer p, ItemStack s, BlockPos at) {
        int hz = freq(s), r = 2 + Math.round(calib(p));
        List<BlockPos> hits = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-r, -r, -r), at.offset(r, r, r))) {
            BlockState st = p.level().getBlockState(q);
            if (!st.isAir() && st.getDestroySpeed(p.level(), q) >= 0 && Resonance.of(st.getBlock()) == hz
                    && com.modtek.core.machine.Protection.canBreak((ServerLevel) p.level(), q, st, p.getUUID())) hits.add(q.immutable());
        }
        if (hits.isEmpty()) {
            p.displayClientMessage(Component.translatable("message.modtek.fork.nothing").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!ready(p, s, COST[1] * hits.size())) return;
        for (BlockPos q : hits) p.level().destroyBlock(q, true, p);
        ((ServerLevel) p.level()).sendParticles(ModParticles.ARC_SPARK.get(), at.getX() + .5, at.getY() + .5, at.getZ() + .5, 20, 1, 1, 1, 0.05);
    }

    private static void wave(ServerPlayer p, ItemStack s) {
        if (!ready(p, s, COST[2])) return;
        int hz = freq(s);
        double r = 6 + 4 * calib(p);
        Vec3 c = p.position();
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(r),
                e -> e != p && !(e instanceof net.minecraft.world.entity.OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())))) {
            Vec3 d = e.position().subtract(c).normalize();
            boolean tuned = Resonance.of(e.getType()) == hz;
            e.knockback(tuned ? 1.6 : 0.3, -d.x, -d.z);
            if (tuned) {
                e.hurt(p.level().damageSources().playerAttack(p), 3f);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1));
            }
        }
        ServerLevel sl = (ServerLevel) p.level();
        for (int k = 0; k < 48; k++) {
            double a = k * Math.PI * 2 / 48;
            sl.sendParticles(ModParticles.DATA_PIXEL.get(), c.x + Math.cos(a) * r * .6, c.y + 1, c.z + Math.sin(a) * r * .6, 1, 0, 0, 0, 0);
        }
        sl.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.5f, 1.6f);
    }

    private static void counter(ServerPlayer p, ItemStack s) {
        if (!ready(p, s, COST[3])) return;
        p.getPersistentData().putInt("ModTekCounterHz", freq(s));
        p.getPersistentData().putLong("ModTekCounterUntil", p.level().getGameTime() + 160);
        p.displayClientMessage(Component.translatable("message.modtek.fork.counter", Resonance.label(freq(s))).withStyle(ChatFormatting.AQUA), true);
        var shield = com.modtek.core.ModSounds.get("photonic.weave");
        if (shield != null) p.level().playSound(null, p.blockPosition(), shield, SoundSource.PLAYERS, 0.8f, 1.6f);
    }

    /** Puxa para perto os itens soltos e as criaturas da frequencia afinada. */
    private static void pull(ServerPlayer p, ItemStack s) {
        if (!ready(p, s, COST[4])) return;
        int hz = freq(s);
        double r = 8 + 6 * calib(p);
        AABB area = new AABB(p.blockPosition()).inflate(r);
        for (var item : p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area)) {
            if (item.getItem().getItem() instanceof net.minecraft.world.item.BlockItem bi && Resonance.of(bi.getBlock()) == hz) {
                item.setPos(p.getX(), p.getY() + 0.2, p.getZ());
                item.setNoPickUpDelay();
            }
        }
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, area, e -> e != p)) {
            if (Resonance.of(e.getType()) != hz) continue;
            Vec3 d = e.position().subtract(p.position()).normalize();
            e.knockback(1.2, d.x, d.z);                             // direcao invertida: vem para o jogador
            e.hurtMarked = true;
        }
        var hum = com.modtek.core.ModSounds.get("resonant_bell.ring");
        if (hum != null) p.level().playSound(null, p.blockPosition(), hum, SoundSource.PLAYERS, 0.8f, 0.4f + hz / 1000f);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return freq(s) != 0;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.modtek.tuning_fork.mode." + MODES[mode(s)]).withStyle(ChatFormatting.AQUA));
        if (freq(s) != 0) tip.add(Component.translatable("tooltip.modtek.tuning_fork.tuned", s.getTag().getString("What"), freq(s)).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.modtek.tuning_fork.help").withStyle(ChatFormatting.DARK_GRAY));
    }
}

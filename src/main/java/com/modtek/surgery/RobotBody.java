package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.ai.AiPersonality;
import com.modtek.core.ModConfig;
import com.modtek.core.ModNetwork;
import com.modtek.core.energy.EnergyCubeBlockEntity;
import com.modtek.robotics.DroneDockBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Cada corpo joga de um jeito. O robotico nao respira, nao come, nao se envenena e pula mais alto, mas tudo gasta
 * bateria: ela anda, voa e conserta o corpo, e sem ela ele fica lento e fraco (nunca morre por isso). O humano se cura comendo.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class RobotBody {
    static final String KEY = "ModTekBattery";
    public static final int CAPACITY = 100_000, CHARGE = 2_500, REPAIR_FE = 500;
    /** FE por segundo: parado, correndo, voando; e por pulo. */
    public static final int IDLE = 15, SPRINT = 50, FLY = 100, JUMP = 25;
    /** Impulso a mais no pulo: sobe perto de 2 blocos. */
    public static final double JUMP_BOOST = 0.12;
    /** Fome fixa do robo: da para correr, mas a cura natural da comida nao liga. */
    private static final int FOOD = 17;

    private RobotBody() {}

    public static int battery(Player p) {
        CompoundTag t = p.getPersistentData();
        return t.contains(KEY) ? t.getInt(KEY) : CAPACITY;
    }

    public static void setBattery(Player p, int fe) {
        p.getPersistentData().putInt(KEY, Math.max(0, Math.min(capacity(p), fe)));
    }

    /** Carga maxima: a do nucleo montado. */
    public static int capacity(Player p) { return Rig.of(p).power().capacity; }

    public static int percent(int fe, int cap) { return (int) (fe * 100L / cap); }

    /** Tem carga para voar e pular alto? No cliente a carga nao existe: quem decide e o servidor. */
    public static boolean powered(Player p) {
        return p.level().isClientSide || !PlayerBodyState.isSynthetic(p) || battery(p) > 0;
    }

    /** Depois da morte o corpo volta com pelo menos 30% de carga. */
    static void copy(CompoundTag from, CompoundTag to) {
        if (from.contains(KEY)) to.putInt(KEY, Math.max(from.getInt(KEY), CAPACITY * 3 / 10));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !PlayerBodyState.isSynthetic(p) || !p.isAlive()) return;
        p.setAirSupply(p.getMaxAirSupply());
        RigPowers.tick(p);
        BodyMind.tick(p);
        BodyForms.tick(p);
        com.modtek.sovereign.item.SovereignArmorItem.powers(p);                       // voo e fogo: do proprio corpo, sem armadura vestida
        if (p.level().getGameTime() % 20 == 0) second(p);
    }

    /** Um segundo de vida do corpo robotico. */
    public static void second(ServerPlayer p) {
        p.getFoodData().setFoodLevel(FOOD);
        p.getFoodData().setSaturation(0f);
        if (!p.getAbilities().instabuild && !p.isSpectator()) {
            AiPersonality chip = BodyUnit.chip(p);
            int before = battery(p), use = p.getAbilities().flying ? Math.round(FLY * (RigEffects.marked(p, Docking.Mark.FLOW) ? .5f : 1f) * (1 - .15f * RigEffects.active(p, Rig.Module.TURBO))) : p.isSprinting() ? SPRINT : IDLE;
            float save = !p.getPersistentData().contains(BodyUnit.KEY) ? 1f : com.modtek.ai.bench.BenchQuality.scale(chip.feDrainMultiplier(), p.getPersistentData().getCompound(BodyUnit.KEY).getInt("ChipQ")) * (chip == AiPersonality.ENGINEER ? .85f : 1f) * (1f - .04f * (BodyUnit.level(p) - 1));
            int fe = before - Math.max(1, Math.round(use * save));
            int cap = capacity(p), rate = Rig.of(p).power().rate;
            if (fe < cap) fe += charge(p, Math.min(chip == AiPersonality.ENGINEER ? rate * 2 : rate, cap - fe));
            if (fe >= REPAIR_FE * 4 && p.getHealth() < p.getMaxHealth() && p.tickCount - p.getLastHurtByMobTimestamp() > 60) {
                p.heal(chip == AiPersonality.COMPANION ? 2f : 1f);
                SkinLayer.drain(p, SkinLayer.PER_HEALED);                                          // a skin se refaz com metal
                fe -= REPAIR_FE;
            }
            setBattery(p, fe);
            int low = cap / 100 * 15;
            if (before > low && fe <= low) {
                BodyMind.say(p, BodyMind.WARN, Component.translatable("ai.modtek.copilot.battery_low"));
                com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "alarm.warn", 0.5f, 1.2f);
            }
            if (battery(p) == 0) {
                if (before > 0) BodyMind.say(p, BodyMind.WARN, Component.translatable("message.modtek.body.battery_empty"));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0, true, false));
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 0, true, false));
            }
        }
        RigEffects.second(p);
    }

    private static final java.util.UUID CHIP_SPEED = java.util.UUID.fromString("5b0f5c55-4d0c-4f6e-9a77-0f6b1c2d3e4f");

    /** Chip Caotico: 10% mais rapido, so dentro do corpo e com carga. */
    @SubscribeEvent
    public static void onChipSpeed(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        var speed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        boolean want = PlayerBodyState.isSynthetic(p) && BodyUnit.chip(p) == AiPersonality.CHAOTIC && battery(p) > 0;
        if (speed == null || want == (speed.getModifier(CHIP_SPEED) != null)) return;
        if (want) speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(CHIP_SPEED, "ModTek chip", .1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL));
        else speed.removeModifier(CHIP_SPEED);
    }

    /** Chip Sentinela: 15% mais dano. */
    @SubscribeEvent
    public static void onHit(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && PlayerBodyState.isSynthetic(p) && BodyUnit.chip(p) == AiPersonality.SENTINEL) e.setAmount(e.getAmount() * 1.15f);
    }

    /** Puxa energia de um Cubo ou Estacao de Drone a ate 2 blocos. */
    private static int charge(ServerPlayer p, int want) {
        BlockPos c = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-2, -1, -2), c.offset(2, 2, 2))) {
            BlockEntity be = p.level().getBlockEntity(q);
            if (!(be instanceof EnergyCubeBlockEntity || be instanceof DroneDockBlockEntity)) continue;
            for (Direction d : Direction.values()) {
                int got = be.getCapability(ForgeCapabilities.ENERGY, d).map(s -> s.extractEnergy(want, false)).orElse(0);
                if (got > 0) return got;
            }
        }
        return 0;
    }

    /** O impulso do pulo e do cliente (RobotBodyClient); aqui so a conta. */
    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && PlayerBodyState.isSynthetic(p) && !p.getAbilities().instabuild) setBattery(p, battery(p) - JUMP);
    }

    /** Veneno e fome sao de quem tem carne. */
    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Applicable e) {
        MobEffect m = e.getEffectInstance().getEffect();
        if ((m == MobEffects.POISON || m == MobEffects.HUNGER) && e.getEntity() instanceof Player p && PlayerBodyState.isSynthetic(p)) e.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Start e) {
        FoodProperties f = e.getItem().getFoodProperties(e.getEntity());
        if (f == null || f.canAlwaysEat() || !(e.getEntity() instanceof ServerPlayer p) || !PlayerBodyState.isSynthetic(p)) return;
        e.setCanceled(true);
        p.displayClientMessage(Component.translatable("message.modtek.body.no_food"), true);
    }

    /** Humano: cada refeicao cura na hora 1 de vida a cada 4 de fome. */
    @SubscribeEvent
    public static void onAte(LivingEntityUseItemEvent.Finish e) {
        FoodProperties f = e.getItem().getFoodProperties(e.getEntity());
        if (f != null && ModConfig.FOOD_HEALS.get() && e.getEntity() instanceof ServerPlayer p && !PlayerBodyState.isSynthetic(p)) p.heal(f.getNutrition() / 4f);
    }
}

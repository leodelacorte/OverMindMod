package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.core.MultiCellBlock;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.machines.MonitoredPlant;
import com.modtek.machines.accelerator.AcceleratorControllerBlockEntity;
import com.modtek.machines.arcreactor.ArcReactorControllerBlockEntity;
import com.modtek.machines.crystallizer.CrystallizerControllerBlockEntity;
import com.modtek.machines.electrochem.ElectrochemControllerBlockEntity;
import com.modtek.machines.furnace.InductionFurnaceBlockEntity;
import com.modtek.machines.piezo.PiezoGeneratorBlockEntity;
import com.modtek.machines.shaping.ShapingMachineBlockEntity;
import com.modtek.machines.supercritical.SupercriticalControllerBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * O corpo trabalha na fabrica: agachado e de mao vazia, ele se liga a uma maquina ou ao terminal de uma usina. Enquanto fica
 * perto, ela rende mais, as pecas gastas sao consertadas por dentro e a usina carrega o corpo. Um minuto ligado a uma usina
 * grande funcionando deixa nele a marca dela, para sempre.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class Docking {
    /** So acrescentar no fim: a posicao e o que fica gravado no corpo. */
    public enum Mark {
        /** Plasma 25% mais forte; escudo 25% maior; voo gasta metade; o metal liquido se refaz sozinho; abre a Singularidade. */
        ARC(0x4DFFE0), CRYSTAL(0x6FA8FF), FLOW(0xFF9A3C), ELECTRO(0x8CF06A), COLLIDER(0xFF5AC8);

        public final int color;

        Mark(int color) { this.color = color; }

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

        @Nullable
        public static Mark of(BlockEntity be) {
            return be instanceof ArcReactorControllerBlockEntity ? ARC : be instanceof CrystallizerControllerBlockEntity ? CRYSTAL : be instanceof SupercriticalControllerBlockEntity ? FLOW
                    : be instanceof ElectrochemControllerBlockEntity ? ELECTRO : be instanceof AcceleratorControllerBlockEntity ? COLLIDER : null;
        }
    }

    public static final int MARK_SECONDS = 60, REACH = 5;

    private record Help(long until, float more) {}

    private static final class Dock {
        final Level level;
        final BlockPos at;
        int seconds;

        Dock(Level level, BlockPos at) {
            this.level = level;
            this.at = at;
        }
    }

    private static final Map<Level, Map<BlockPos, Help>> HELP = new WeakHashMap<>();
    private static final Map<UUID, Dock> DOCKS = new ConcurrentHashMap<>();

    private Docking() {}

    // ------------------------------------------------------------------ a maquina pergunta
    public static float boost(BlockEntity be) { return be.getLevel() == null ? 1 : boost(be.getLevel(), be.getBlockPos()); }

    /** Quanto esta maquina rende a mais agora: 1 = nada. */
    public static float boost(Level level, BlockPos at) {
        if (!(level instanceof ServerLevel)) return 1;
        Map<BlockPos, Help> all = HELP.get(level);
        Help h = all == null ? null : all.get(at);
        if (h == null) return 1;
        long left = h.until - level.getGameTime();
        if (left > 0 && left < 2_400) return 1 + h.more;
        all.remove(at);
        return 1;
    }

    /** Ajuda uma maquina por um tempo. Duas ajudas nao somam: vale a maior. */
    public static void help(BlockEntity be, float more, int ticks) {
        if (!(be.getLevel() instanceof ServerLevel level)) return;
        long until = level.getGameTime() + ticks;
        float now = boost(be) - 1;
        if (now > more + 1e-4f) return;
        HELP.computeIfAbsent(level, k -> new HashMap<>()).put(be.getBlockPos().immutable(), new Help(until, more));
    }

    /** Da para se ligar nesta? */
    public static boolean fits(@Nullable BlockEntity be) {
        return be instanceof MonitoredPlant && !(be instanceof PiezoGeneratorBlockEntity) || be instanceof UtilityMachine || be instanceof InductionFurnaceBlockEntity || be instanceof ShapingMachineBlockEntity;
    }

    // ------------------------------------------------------------------ o jogador no corpo
    @Nullable
    public static BlockPos of(ServerPlayer p) {
        Dock d = DOCKS.get(p.getUUID());
        return d == null ? null : d.at;
    }

    public static float power(ServerPlayer p) { return .1f + .05f * BodyMind.version(p); }

    @SubscribeEvent
    public static void onClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !toggle(p, e.getPos())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Liga ou solta. Falso: aqui nao ha o que ligar. */
    public static boolean toggle(ServerPlayer p, BlockPos pos) {
        if (!PlayerBodyState.isSynthetic(p) || p.isSpectator() || BodyPilot.active(p) || SurgeryScene.busy(p)) return false;
        BlockState s = p.level().getBlockState(pos);
        BlockPos at = s.getBlock() instanceof MultiCellBlock m ? m.masterPos(s, pos) : pos.immutable();
        BlockEntity be = p.level().getBlockEntity(at);
        if (!fits(be) || !p.level().mayInteract(p, at)) return false;
        if (at.equals(of(p))) {
            undock(p, true);
            return true;
        }
        if (RobotBody.battery(p) <= 0) return false;
        DOCKS.put(p.getUUID(), new Dock(p.level(), at));
        help(be, power(p), 40);
        RigPowers.fx(p, RigPowers.FX_DOCK, Vec3.atCenterOf(at));
        com.modtek.core.ModSounds.play(p.level(), at, "mechanical_arm.grab", .7f, 1.3f);
        tell(p, "on", s.getBlock().getName(), Math.round(power(p) * 100));
        return true;
    }

    private static void undock(ServerPlayer p, boolean say) {
        if (DOCKS.remove(p.getUUID()) != null && say) tell(p, "off");
    }

    private static void tell(ServerPlayer p, String key, Object... a) { p.displayClientMessage(Component.translatable("message.modtek.dock." + key, a).withStyle(ChatFormatting.AQUA), true); }

    /** Uma vez por segundo, com o jogador no corpo. */
    static void second(ServerPlayer p) {
        Dock d = DOCKS.get(p.getUUID());
        if (d == null) return;
        BlockEntity be = d.level == p.level() && p.level().isLoaded(d.at) ? p.level().getBlockEntity(d.at) : null;
        if (!fits(be) || p.distanceToSqr(Vec3.atCenterOf(d.at)) > REACH * REACH || !RigEffects.spend(p, 40)) {
            undock(p, true);
            return;
        }
        d.seconds++;
        help(be, power(p), 40);
        if (d.seconds % 3 == 0) RigPowers.fx(p, RigPowers.FX_DOCK, Vec3.atCenterOf(d.at));
        int weld = RigEffects.active(p, Rig.Module.WELDER);
        if (d.seconds % 5 == 0 && weld > 0 && RigPowers.mendInside(p, be, weld)) RigPowers.fx(p, RigPowers.FX_WELD, Vec3.atCenterOf(d.at));
        if (!(be instanceof MonitoredPlant plant) || !plant.plantRunning() || plant.plantOutput() <= 0) return;
        RobotBody.setBattery(p, RobotBody.battery(p) + (int) Math.min(Rig.of(p).power().rate, plant.plantOutput() * 2));      // 10% do que ela gera em um segundo
        Mark m = Mark.of(be);
        if (m == null || Rig.of(p).has(m)) return;
        String key = "ModTekMark_" + m.id();
        int n = p.getPersistentData().getInt(key) + 1;
        p.getPersistentData().putInt(key, n);
        if (n < MARK_SECONDS) {
            tell(p, "marking", Component.translatable("gui.modtek.mark." + m.id()), n, MARK_SECONDS);
            return;
        }
        p.getPersistentData().remove(key);
        Rig.set(p, Rig.of(p).mark(m));
        RigPowers.fx(p, RigPowers.FX_SLAM, p.position().add(0, .2, 0));
        BodyMind.say(p, BodyMind.INFO, Component.translatable("ai.modtek.mark." + m.id()));
        com.modtek.core.diary.Diary.event(p, "mark");
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { DOCKS.remove(e.getEntity().getUUID()); }
}

package com.modtek.surgery;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.modtek.ModTek;
import com.modtek.ai.AiAssistant;
import com.modtek.ai.AiSiteDesign;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.AiVersion;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.ai.PlantScanner;
import com.modtek.core.ModNetwork;
import com.modtek.datacenter.DataNetwork;
import com.modtek.datacenter.os.OsState;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Efeitos ativos/passivos dos implantes ciberneticos instalados na Camara Cirurgica:
 * - Link Neural: digite "!ia <pergunta>" no chat de qualquer lugar da dimensao para falar com sua IA!
 * - Exosservo Cinetico: velocidade + AttributeModifier limpo de Step Assist (+0.5).
 * - Nucleo Termorregulador: imunidade a fogo/congelamento.
 * - Visor Optico: HUD sincronizado do servidor (OpticHudOverlay).
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ImplantEvents {
    private static final UUID EXO_STEP_UUID = UUID.fromString("8d21b208-7f4b-4e92-9b2a-7a3e61204f11");
    private static final AttributeModifier EXO_STEP_MOD =
            new AttributeModifier(EXO_STEP_UUID, "modtek_exo_step", 0.5, AttributeModifier.Operation.ADDITION);

    private ImplantEvents() {}

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        PlayerImplants.copy(event.getOriginal(), event.getEntity());
        if (event.getEntity() instanceof ServerPlayer sp) {
            ModNetwork.sendTo(sp, ModNetwork.SyncImplantsPacket.of(sp));
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            com.modtek.surgery.PlayerImplants.migrateLegacy(sp);
            // Entrega o Manual de Engenharia uma unica vez no primeiro login!
            if (!sp.getPersistentData().getBoolean("ModTekGotManual")) {
                sp.getPersistentData().putBoolean("ModTekGotManual", true);
                net.minecraft.world.item.ItemStack book = new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.GENERATOR_MANUAL.get());
                if (!sp.getInventory().add(book)) sp.drop(book, false);
            }
            ModNetwork.sendTo(sp, ModNetwork.SyncImplantsPacket.of(sp));
        }
    }

    /** Link Neural: "!ia <pergunta>" no chat fala direto com a IA publicada na rede! */
    @SubscribeEvent
    public static void onServerChat(ServerChatEvent event) {
        ServerPlayer sp = event.getPlayer();
        String msg = event.getRawText().trim();
        String start = msg.toLowerCase(java.util.Locale.ROOT);
        if (!start.startsWith("!ia") && !start.startsWith("!ai")) return;
        event.setCanceled(true);
        String order = msg.substring(3).trim();                                       // ordem para o corpo: a IA dele ouve sem Link Neural
        if (com.modtek.robotics.BodyOrders.hear(sp, order, sp::sendSystemMessage, com.modtek.surgery.PlayerBodyState.isSynthetic(sp))) return;
        if (!PlayerImplants.has(sp, ImplantType.NEURAL_LINK)) {
            sp.sendSystemMessage(Component.translatable("text.modtek.neural.no_implant").withStyle(ChatFormatting.RED));
            return;
        }
        String query = order.isEmpty() ? "status" : order;
        sp.sendSystemMessage(Component.literal("> " + msg.substring(0, 3) + " " + com.modtek.ai.AiWords.hidePassword(query)).withStyle(ChatFormatting.GRAY));
        if (!askBase(sp, query, line -> sp.sendSystemMessage(Component.empty().withStyle(ChatFormatting.AQUA).append(line)))) sp.sendSystemMessage(Component.translatable("text.modtek.neural.no_signal").withStyle(ChatFormatting.GOLD));
    }

    /** Pergunta ou ordem para a IA da rede ao alcance. Falso = sem sinal. */
    public static boolean askBase(ServerPlayer sp, String query, java.util.function.Consumer<Component> say) {
        ServerLevel sl = sp.serverLevel();
        ModNetworkSavedData data = ModNetworkSavedData.get(sl.getServer());
        // a sua rede vem antes da rede de outro jogador, mesmo que a dele seja de versao maior
        ModNetworkSavedData.Entry net = data.reachableAll(sl, sp.blockPosition()).stream()
                .filter(e -> sp.getUUID().toString().equals(data.owner(e.dimension(), e.pos())))
                .max(java.util.Comparator.comparingInt(ModNetworkSavedData.Entry::version))
                .orElseGet(() -> data.reachable(sl, sp.blockPosition()));
        if (net == null || !net.online()) return false;
        BlockPos tp = net.blockPos();
        AiTerminalBlockEntity term = net.dimension().equals(sl.dimension().location().toString()) && sl.isLoaded(tp) && sl.getBlockEntity(tp) instanceof AiTerminalBlockEntity t ? t : null;
        DataNetwork.Cluster c = term != null ? DataNetwork.scan(sl, tp) : null;
        List<OsState.Plant> plants = new ArrayList<>();
        int total = 0;
        if (term != null) {
            for (PlantScanner.Found f : PlantScanner.scan(sl, tp, PlantScanner.radius(AiVersion.byId(net.version())))) {
                int out = Math.round(f.plant().plantOutput());
                total += out;
                if (plants.size() < 24) plants.add(new OsState.Plant(f.name(), f.pos().asLong(), out, f.plant().plantRunning(), term.controls(f)));
            }
        }
        OsState state = new OsState(0, net.name(), net.version(), 5, OsState.LINK_WAN,
                c == null ? 0 : c.ramGb(), c == null ? 0 : c.vramGb(), c == null ? 0 : c.storageGb(), c == null ? 0 : c.cpuScore(),
                c == null ? 0 : c.racks().size(), c == null ? 0 : c.runningRacks(), c == null ? 0 : c.maxTemp(),
                c == null ? 0 : c.feDraw(), c == null ? 0 : c.overheated(),
                true, term != null && term.autoOptimize(), total, plants, List.of(), new int[8], true, 0,
                net.site() != null ? net.site() : AiSiteDesign.defaultFor(net.name()), List.of(),
                new int[0], List.of(), "", false, 80, term != null ? term.visits() : 0,
                term != null ? term.trainingTarget() : 0,
                term != null ? term.trainingPct() : 0,
                term != null ? term.trainingEtaSeconds() : 0,
                List.of(), List.of());

        com.modtek.ai.AiCommands.handle(sl, sp.blockPosition(), state, term, sp, query, say, true);
        return true;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player p = event.player;
        if (p.level().isClientSide) return;

        // Exo-Servo: clean AttributeModifier for Step Assist + speed boost (respects PC toggle!)
        AttributeInstance stepAttr = p.getAttribute(ForgeMod.STEP_HEIGHT_ADDITION.get());
        boolean flesh = !com.modtek.surgery.PlayerBodyState.isSynthetic(p);                       // no corpo robotico o chip vira +1 Mk no modulo dele
        boolean hasExo = flesh && PlayerImplants.isEnabled(p, ImplantType.EXO_SERVO);
        if (hasExo) {
            if (p.tickCount % 40 == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 0, true, false, false));
            }
            if (stepAttr != null && stepAttr.getModifier(EXO_STEP_UUID) == null) {
                stepAttr.addPermanentModifier(EXO_STEP_MOD);
            }
        } else if (stepAttr != null && stepAttr.getModifier(EXO_STEP_UUID) != null) {
            stepAttr.removeModifier(EXO_STEP_UUID);
        }

        // Thermal Core: fire & freezing immunity
        if (flesh && PlayerImplants.isEnabled(p, ImplantType.THERMAL_CORE)) {
            if (p.isOnFire()) p.clearFire();
            if (p.getTicksFrozen() > 0) p.setTicksFrozen(0);
            if (p.tickCount % 60 == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, false));
            }
        }
    }

    /** Escudo Cinetico: absorve 60% do dano recebido com efeito de campo de forca! */
    @SubscribeEvent
    public static void onLivingHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getEntity() instanceof Player p && !p.level().isClientSide
                && !com.modtek.surgery.PlayerBodyState.isSynthetic(p) && PlayerImplants.isEnabled(p, ImplantType.KINETIC_SHIELD)) {
            event.setAmount(event.getAmount() * 0.4f);
            var shield = com.modtek.core.ModSounds.get("photonic.weave");
            if (shield != null) p.level().playSound(null, p.blockPosition(), shield, net.minecraft.sounds.SoundSource.PLAYERS, 0.4f, 1.5f);
            if (p.level() instanceof ServerLevel sl) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                        p.getX(), p.getY() + 1.0, p.getZ(), 8, 0.4, 0.5, 0.4, 0.05);
            }
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) ModNetwork.sendTo(sp, ModNetwork.SyncImplantsPacket.of(sp));
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) ModNetwork.sendTo(sp, ModNetwork.SyncImplantsPacket.of(sp));
    }
}

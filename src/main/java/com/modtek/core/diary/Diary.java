package com.modtek.core.diary;

import com.modtek.ModTek;
import com.modtek.core.AdvancementHelper;
import com.modtek.core.ModItems;
import com.modtek.core.ModNetwork;
import com.modtek.core.ModSounds;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.surgery.BodyUnit;
import com.modtek.surgery.PlayerBodyState;
import com.modtek.surgery.PlayerImplants;
import com.modtek.surgery.Rig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Diario do Engenheiro: um objetivo por vez, da primeira celula ate a IA, o corpo dela e o jogador dentro dele. Da IA em
 * diante quem conta e ela. As maquinas avisam o que aconteceu ({@link #near}); o Diario fecha a etapa, entrega o premio (sempre o mesmo,
 * nada de sorteio) e concede as conquistas por acao. Fica no NBT que sobrevive a morte.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class Diary {
    /** Capitulos da historia: a oficina, a IA, o corpo dela, voce dentro. */
    public static final int WORKSHOP = 0, MIND = 1, HER_BODY = 2, YOU = 3, CHAPTERS = 4;
    private static final String KEY = "ModTekDiary";
    private static final double RANGE = 16;
    private static final String PAID = "Paid_";

    /** Uma historia so, nesta ordem. icons = o que se usa nesta etapa; reward = "item*quantidade". O nome e o que fica gravado. */
    public enum Step {
        ENERGY("generate", WORKSHOP, "peltier_generator", "peltier_generator minecraft:magma_block minecraft:water_bucket energy_cable", "energy_cable*16"),
        FURNACE("melt", WORKSHOP, "induction_furnace", "induction_furnace ingot_mold", "engineering_wrench*1 brass_ingot*3"),
        STEEL("steel", WORKSHOP, "carbon_steel_ingot", "minecraft:iron_ingot minecraft:coal carbon_steel_ingot", "lathe_bit_steel*1"),
        LATHE("shape", WORKSHOP, "cnc_lathe", "cnc_lathe lathe_bit_steel precision_shaft", "bearing_ring*4 micrometric_screw*1"),
        BENCH("assemble", WORKSHOP, "engineering_workbench", "engineering_workbench mechanical_arm engineering_wrench", "speed_upgrade*1"),
        PROTO("prototype", WORKSHOP, "body_prototype", "body_prototype precision_shaft bearing_ring brass_ingot", "carbon_steel_ingot*4"),
        AUTOMATE("automate", WORKSHOP, "mechanical_arm", "mechanical_arm engineering_wrench minecraft:chest mechanical_drill", "item_pipe*12 efficiency_upgrade*1"),
        FARM("farm", WORKSHOP, "farm_station", "farm_station farm_rail farm_head_blade farm_head_planter farm_head_collector", "farm_beam*1"),
        PLANT("form", MIND, "crystallizer_controller", "crystallizer_controller supercritical_controller electrochem_controller", "energy_cable_t2*8 silicon_wafer*2"),
        RACK("rack", MIND, "datacenter_rack", "datacenter_rack motherboard_item cpu_tier1 ram_16gb drive_500gb rack_cooler", "network_cable*8 ram_16gb*1"),
        CORE("ai_core", MIND, "neural_bench", "neural_bench silicon_wafer minecraft:gold_ingot industrial_acid_bucket ai_core", "contact_pin*4 minecraft:gold_ingot*2"),
        AI("ai", MIND, "ai_terminal", "ai_core ai_terminal network_cable network_router", "neural_drive*1 speed_upgrade*1"),
        IMPLANT("implant", HER_BODY, "surgical_chamber", "surgical_chamber neural_link_implant", "resonator_crystal*2"),
        UNIT("android", HER_BODY, "android_chassis", "body_prototype android_chassis neural_drive energy_cube_t1", "energy_cable_t3*8"),
        UNIT_SKILL("android_level", HER_BODY, "chip_engineer", "chip_engineer chip_sentinel chip_companion", "speed_upgrade*2"),
        MODULE("rig_module", HER_BODY, "module_sensor", "android_skin_station module_sensor module_shield module_legs", "circuit_die*2"),
        PILLAR("pillar", HER_BODY, "photonic_chip", "photonic_chip cymatic_chip echo_chip", "efficiency_upgrade*2"),
        SYNTHETIC("body", YOU, "advanced_surgery_station", "advanced_surgery_station cryo_chamber", "titanium_ingot*8"),
        FLIGHT("fly", YOU, "sovereign_chestplate", "sovereign_chestplate injection_warrior", "energy_cable_t4*8"),
        MARK("mark", YOU, "arc_reactor_controller", "arc_reactor_controller crystallizer_controller accelerator_controller", "titanium_plate*4"),
        FORM("body_form", YOU, "core_supercapacitor", "core_supercapacitor core_antimatter", "exotic_isotope*1");

        public final String event, icon;
        public final int chapter;
        private final String icons, reward;

        Step(String event, int chapter, String icon, String icons, String reward) {
            this.event = event;
            this.chapter = chapter;
            this.icon = icon;
            this.icons = icons;
            this.reward = reward;
        }

        public String key() { return "diary.modtek." + name().toLowerCase(java.util.Locale.ROOT); }

        public List<ItemStack> needs() { return stacks(icons); }

        public List<ItemStack> rewards() { return stacks(reward); }
    }

    /** O que a maquina avisou -> conquista por acao. */
    private static final Map<String, String> ADVANCEMENTS = Map.ofEntries(
            Map.entry("generate", "first_generator"), Map.entry("melt", "induction_furnace"), Map.entry("shape", "primeira_peca"),
            Map.entry("cut", "corte"), Map.entry("hammer", "martelo"), Map.entry("leach", "lixiviacao"), Map.entry("automate", "automacao_mecanica"),
            Map.entry("module", "modulos"), Map.entry("pipe", "automation_pipes"), Map.entry("form", "multiblock_era2"), Map.entry("collider", "accelerator"),
            Map.entry("rack", "datacenter_rack"), Map.entry("ai", "ai_online"), Map.entry("pc", "pc_built"), Map.entry("surgery", "surgical_chamber"),
            Map.entry("implant", "first_implant"), Map.entry("pillar", "pillar_chip"), Map.entry("prism", "prisma"), Map.entry("echo", "eco"),
            Map.entry("prototype", "prototype"), Map.entry("mark", "plant_mark"), Map.entry("drone", "drone_construtor"), Map.entry("project", "meus_projetos"));

    private Diary() {}

    public static Item item(String id) {
        return ForgeRegistries.ITEMS.getValue(id.indexOf(':') >= 0 ? new ResourceLocation(id) : ModTek.id(id));
    }

    private static List<ItemStack> stacks(String text) {
        List<ItemStack> out = new ArrayList<>();
        for (String s : text.split(" ")) {
            int star = s.indexOf('*');
            Item i = item(star < 0 ? s : s.substring(0, star));
            if (i != null && i != Items.AIR) out.add(new ItemStack(i, star < 0 ? 1 : Integer.parseInt(s.substring(star + 1))));
        }
        return out;
    }

    // ------------------------------------------------------------------ estado
    private static CompoundTag tag(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag keep = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!keep.contains(KEY)) {
            CompoundTag t = new CompoundTag();
            t.putBoolean("Story", true);
            t.putBoolean("Stamps", true);
            keep.put(KEY, t);
        }
        CompoundTag t = keep.getCompound(KEY);
        if (!t.getBoolean("Story")) {                                              // mundo de antes da historia unica: nao volta para a oficina
            t.putBoolean("Story", true);
            if (done(t, Step.AUTOMATE)) t.putBoolean(Step.PROTO.name(), true);
        }
        if (!t.getBoolean("Farm")) {                                               // quem ja passou da oficina nao volta pela farm
            t.putBoolean("Farm", true);
            if (done(t, Step.PLANT)) {
                t.putBoolean(Step.FARM.name(), true);
                t.putBoolean(PAID + Step.FARM.name(), true);
            }
        }
        if (!t.getBoolean("Stamps")) {                                             // mundo de antes dos carimbos: o que esta feito ja foi pago
            t.putBoolean("Stamps", true);
            for (Step s : Step.values()) if (done(t, s)) t.putBoolean(PAID + s.name(), true);
        }
        return t;
    }

    public static CompoundTag state(Player p) { return tag(p).copy(); }

    public static boolean done(CompoundTag t, Step s) { return t.getBoolean(s.name()); }

    /** Feita, mas com o premio ainda esperando no carimbo da pagina. */
    public static boolean waiting(CompoundTag t, Step s) { return done(t, s) && !t.getBoolean(PAID + s.name()); }

    /** Ja recebeu o livro? Antes disso nada aparece na tela. */
    public static boolean started(CompoundTag t) { return t.getBoolean("Given"); }

    /** O jogador apertou o carimbo: entrega o premio da etapa, uma vez so. */
    public static boolean claim(ServerPlayer p, Step s) {
        CompoundTag t = tag(p);
        if (!waiting(t, s)) return false;
        t.putBoolean(PAID + s.name(), true);
        for (ItemStack r : s.rewards()) if (!p.getInventory().add(r)) p.drop(r, false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1.2f);
        send(p, null, false);
        return true;
    }

    /** O objetivo de agora, ou null: acabou tudo. */
    @Nullable
    public static Step current(CompoundTag t) {
        for (Step s : Step.values()) if (!done(t, s)) return s;
        return null;
    }

    public static void send(ServerPlayer p, @Nullable Step finished, boolean open) {
        if (p.connection == null || p instanceof FakePlayer) return;
        ModNetwork.sendTo(p, new ModNetwork.DiaryPacket(state(p), finished == null ? -1 : finished.ordinal(), open));
    }

    // ------------------------------------------------------------------ avisos
    /** Uma maquina fez algo aqui: vale para quem esta a ate 16 blocos. Barato: pode ser chamado a cada segundo. */
    public static void near(@Nullable Level level, BlockPos at, String event) {
        if (!(level instanceof ServerLevel sl)) return;
        for (ServerPlayer p : sl.players()) {
            if (!p.isSpectator() && p.distanceToSqr(at.getX() + .5, at.getY() + .5, at.getZ() + .5) <= RANGE * RANGE) event(p, event, at);
        }
    }

    public static void event(ServerPlayer p, String event) { event(p, event, p.blockPosition()); }

    public static void event(ServerPlayer p, String event, BlockPos at) {
        String adv = ADVANCEMENTS.get(event);
        if (adv != null) AdvancementHelper.award(p, adv);
        CompoundTag t = tag(p);
        boolean cheer = false;
        if ((event.equals("form") || event.equals("ai")) && !t.getBoolean("Cheer_" + event)) {
            t.putBoolean("Cheer_" + event, true);
            celebrate(p, at, event);
            cheer = true;
        }
        Step s = current(t);
        if (s == null || !s.event.equals(event)) return;                       // so a etapa da vez: passar perto da base alheia nao pula tudo
        t.putBoolean(s.name(), true);
        if (!cheer) p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.35f);
        send(p, cheer ? null : s, false);                                         // um aviso por vez: com titulo grande, o cartao fica quieto
        Step next = current(t);
        if (next != null && next.chapter >= HER_BODY) t.putInt("Voice", cheer ? 6 : 4);   // ela fala depois, sem cobrir o aviso
    }

    /** Da IA em diante quem conta a historia e ela: diz por que quer o proximo passo. */
    private static void voice(ServerPlayer p, Step s) {
        if (p.connection == null) return;
        var net = com.modtek.surgery.BodyLink.net(p.serverLevel(), p.blockPosition(), p.getUUID());
        String name = net == null || net.name().isBlank() ? Component.translatable("diary.modtek.her").getString() : net.name();
        p.sendSystemMessage(Component.literal("<" + name + "> ").append(Component.translatable(s.key() + ".why")).withStyle(ChatFormatting.AQUA));
    }

    /** A primeira usina e a primeira IA: titulo na tela, som e uma coluna de luz em cima dela. */
    private static void celebrate(ServerPlayer p, BlockPos at, String event) {
        if (p.connection != null) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("diary.modtek.cheer." + event + ".sub")));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("diary.modtek.cheer." + event)));
        }
        ServerLevel l = p.serverLevel();
        l.playSound(null, at, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1f);
        ModSounds.play(l, at, "matter_synthesizer.done", 0.8f, 0.9f);
        double x = at.getX() + .5, y = at.getY() + 1.2, z = at.getZ() + .5;
        for (int k = 0; k < 24; k++) {
            double a = k * Math.PI / 12;
            l.sendParticles(ParticleTypes.END_ROD, x + Math.cos(a) * 1.8, y, z + Math.sin(a) * 1.8, 0, 0, 1, 0, 0.12 + (k % 4) * 0.05);
        }
        l.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 1.5, z, 60, 1.6, 1.5, 1.6, 0.05);
    }

    // ------------------------------------------------------------------ entrega do livro e etapas que nao sao de maquina
    private static void give(ServerPlayer p) {
        CompoundTag t = tag(p);
        if (t.getBoolean("Given")) return;
        t.putBoolean("Given", true);
        ItemStack book = new ItemStack(ModItems.ENGINEER_DIARY.get());
        if (!p.getInventory().add(book)) p.drop(book, false);
        p.displayClientMessage(Component.translatable("diary.modtek.received"), false);
        send(p, null, false);
    }

    private static boolean ours(ItemStack s) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && id.getNamespace().equals(ModTek.MOD_ID);
    }

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || !ours(e.getCrafting())) return;
        if (e.getCrafting().is(ModItems.ENGINEER_DIARY.get())) {
            tag(p).putBoolean("Given", true);
            send(p, null, false);
        }
        else give(p);
    }

    @SubscribeEvent
    public static void onPickup(PlayerEvent.ItemPickupEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && ours(e.getStack())) give(p);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) send(p, null, false);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.tickCount % 20 != 7 || !(e.player instanceof ServerPlayer p)) return;
        check(p);
        CompoundTag t = tag(p);
        int wait = t.getInt("Voice");
        if (wait == 0) return;
        t.putInt("Voice", wait - 1);
        Step s = current(t);
        if (wait == 1 && s != null) voice(p, s);
    }

    /** Uma vez por segundo: so olha o que a etapa da vez pede. */
    public static void check(ServerPlayer p) {
        Step s = current(tag(p));
        if (s == Step.STEEL && p.getInventory().contains(new ItemStack(ModItems.CARBON_STEEL_INGOT.get()))) event(p, "steel");
        else if (s == Step.SYNTHETIC && PlayerBodyState.isSynthetic(p)) event(p, "body");
        else if (s == Step.FLIGHT && PlayerBodyState.isSynthetic(p) && p.getAbilities().flying && !p.isCreative()) event(p, "fly");
        else if (s == Step.IMPLANT && PlayerImplants.count(p) > 0) event(p, "implant");              // o que ja foi feito antes da hora tambem vale
        else if (s == Step.PILLAR && PlayerImplants.data(p).anyPillar()) event(p, "pillar");
        else if (s == Step.MARK && Rig.of(p).marks() != 0) event(p, "mark");
        else if (s == Step.UNIT || s == Step.UNIT_SKILL || s == Step.MODULE) body(p, s);
    }

    /** O corpo dela, por perto ou com o jogador dentro. */
    private static void body(ServerPlayer p, Step s) {
        boolean in = PlayerBodyState.isSynthetic(p);
        int level = in ? BodyUnit.level(p) : 0;
        boolean here = in, mods = in && any(Rig.of(p));
        for (AiAndroidEntity b : p.level().getEntitiesOfClass(AiAndroidEntity.class, p.getBoundingBox().inflate(24), x -> p.getUUID().equals(x.ownerUuid()))) {
            here |= !b.aiName().equals(com.modtek.surgery.BodyLink.NEW_BODY);
            level = Math.max(level, b.skillLevel());
            mods |= any(b.rig());
        }
        if (s == Step.UNIT && here) event(p, "android");
        else if (s == Step.UNIT_SKILL && level >= AiAndroidEntity.SKILL_LEVEL) event(p, "android_level");
        else if (s == Step.MODULE && mods) event(p, "rig_module");
    }

    private static boolean any(Rig r) {
        for (Rig.Module m : Rig.Module.values()) if (r.level(m) > 0) return true;
        return false;
    }
}

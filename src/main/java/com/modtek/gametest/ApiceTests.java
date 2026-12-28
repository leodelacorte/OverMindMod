package com.modtek.gametest;

import com.mojang.authlib.GameProfile;
import com.modtek.ModTek;
import com.modtek.ai.AiAssistant;
import com.modtek.ai.AiAssistant.Effect;
import com.modtek.ai.AiForecast;
import com.modtek.ai.AiGoals;
import com.modtek.ai.AiMemorySavedData;
import com.modtek.ai.AiPast;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.surgery.BodyArmor;
import com.modtek.surgery.BodyForms;
import com.modtek.surgery.BodyForms.Form;
import com.modtek.surgery.BodyUnit;
import com.modtek.surgery.PlayerBodyState;
import com.modtek.surgery.Reserve;
import com.modtek.surgery.Rig;
import com.modtek.surgery.Rig.Module;
import com.modtek.surgery.RigPowers;
import com.modtek.surgery.RobotBody;
import com.modtek.surgery.SkinLayer;
import com.modtek.surgery.Swarm;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Duas camadas do corpo, formas, enxame, corpo reserva; metas, previsao e lembrancas da IA. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ApiceTests {
    private static final String BOX = "caixa_teste";

    private ApiceTests() {}

    private static ServerPlayer robot(GameTestHelper h, BlockPos at) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "robo")) {
            @Override public void teleportTo(double x, double y, double z) { setPos(x, y, z); }

            @Override public void teleportTo(ServerLevel l, double x, double y, double z, float yaw, float pitch) { setPos(x, y, z); }

            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource s) { return false; }
        };
        p.getAbilities().instabuild = false;
        PlayerBodyState.enterBody(p, null);
        BodyUnit.of(p).putInt("AiVersion", 4);
        Rig.set(p, Rig.NONE.withAi(4).withCore(3).with(Module.PLASMA, 1, true));
        RobotBody.setBattery(p, 350_000_000);
        var v = h.absolutePos(at).getCenter();
        p.moveTo(v.x, v.y - .5, v.z, 0, 0);
        return p;
    }

    private static AiAndroidEntity bot(GameTestHelper h, BlockPos at, ServerPlayer owner) {
        AiAndroidEntity b = ModEntities.AI_ANDROID.get().create(h.getLevel());
        BlockPos p = h.absolutePos(at);
        b.moveTo(p.getX() + .5, p.getY(), p.getZ() + .5);
        b.applyIdentity("Aurora", 4, AiPersonality.ANALYST, 0xFF35D6F0, 0xFFAFF4FF, owner.getUUID());
        b.setEnergy(90_000);
        h.getLevel().addFreshEntity(b);
        return b;
    }

    private static ItemStack chest(ServerPlayer p) { return BodyArmor.part(p, EquipmentSlot.CHEST); }

    private static String key(Component c) { return c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString(); }

    // ------------------------------------------------------------------ duas camadas
    @GameTest(template = BOX)
    public static void metalPagaSkinDanoEPoderes(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3));
        MetalReserve.set(chest(p), 1000);
        h.assertTrue(SkinLayer.toggle(p).equals("skin_off") && SkinLayer.off(p) && MetalReserve.get(chest(p)) == 1000, "recolher deveria ser de graca");
        h.assertTrue(SkinLayer.toggle(p).equals("skin_on") && !SkinLayer.off(p) && MetalReserve.get(chest(p)) < 1000, "formar deveria gastar metal");
        SkinLayer.toggle(p);
        MetalReserve.set(chest(p), 0);
        h.assertTrue(SkinLayer.toggle(p).equals("skin_no_metal") && SkinLayer.off(p), "formou skin sem metal");
        h.assertTrue("no_metal".equals(RigPowers.use(p, Module.PLASMA)), "poder sem metal: " + RigPowers.use(p, Module.PLASMA));
        MetalReserve.set(chest(p), 1000);
        p.getPersistentData().remove("ModTekModWait");
        String no = RigPowers.use(p, Module.PLASMA);
        h.assertTrue(no == null && MetalReserve.get(chest(p)) < 1000, "o plasma nao gastou metal: " + no);
        h.succeed();
    }

    /** O metal e do corpo: vai com ele para fora, para o disco, e volta. */
    @GameTest(template = BOX)
    public static void metalMoraNoCorpo(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3));
        MetalReserve.set(chest(p), 420);
        AiAndroidEntity b = BodyUnit.leave(p, p.position(), 0);
        h.assertTrue(Math.abs(b.metal() - .42) < .002, "o corpo saiu com outro metal: " + b.metal());
        CompoundTag t = new CompoundTag();
        b.addAdditionalSaveData(t);
        AiAndroidEntity copy = ModEntities.AI_ANDROID.get().create(h.getLevel());
        copy.readAdditionalSaveData(t);
        h.assertTrue(Math.abs(copy.metal() - .42) < .002, "o disco esqueceu o metal: " + copy.metal());
        b.invulnerableTime = 0;
        b.hurt(h.getLevel().damageSources().generic(), 4);
        h.assertTrue(b.metal() < .42, "apanhar deveria rasgar a skin do corpo");
        BodyUnit.enter(p, b);
        h.assertTrue(Math.abs(MetalReserve.get(chest(p)) - b.metal() * 1000) < 2, "entrar mudou o metal: " + MetalReserve.get(chest(p)));
        h.succeed();
    }

    // ------------------------------------------------------------------ formas
    @GameTest(template = BOX)
    public static void formaMechaCobraEAcaba(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3));
        MetalReserve.set(chest(p), 100);
        h.assertTrue("metal".equals(BodyForms.check(p, Form.MECHA)), "sem metal: " + BodyForms.check(p, Form.MECHA));
        MetalReserve.set(chest(p), 1000);
        BodyUnit.of(p).putInt("AiVersion", 2);
        h.assertTrue("version".equals(BodyForms.check(p, Form.MECHA)), "v2 nao pode");
        BodyUnit.of(p).putInt("AiVersion", 4);
        float hp = p.getMaxHealth();
        int fe = RobotBody.battery(p);
        h.assertTrue(key(BodyForms.use(p, Form.MECHA)).equals("ai.modtek.form.mecha.start") && BodyForms.of(p) == Form.MECHA, "nao virou");
        h.assertTrue(p.getMaxHealth() == hp + 40 && RobotBody.battery(p) == fe - Form.MECHA.fe && Math.abs(MetalReserve.get(chest(p)) - (1000 - Form.MECHA.metal)) < 1, "preco ou vida errados");
        for (int i = 0; i < Form.MECHA.ticks; i++) BodyForms.tick(p);
        h.assertTrue(BodyForms.of(p) == null && p.getMaxHealth() == hp && p.getHealth() <= hp, "a forma nao acabou direito");
        h.assertTrue("wait".equals(BodyForms.check(p, Form.MECHA)) && BodyForms.waiting(p, Form.MECHA) > 0, "deveria esperar");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void singularidadeEsvaziaOCorpo(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3));
        MetalReserve.set(chest(p), 1000);
        Husk z = h.spawn(EntityType.HUSK, new BlockPos(5, 2, 5));
        AiAndroidEntity mine = bot(h, new BlockPos(1, 2, 5), p);
        h.assertTrue("mark".equals(BodyForms.check(p, Form.SINGULARITY)), "Singularidade sem a marca do Acelerador");
        Rig.set(p, Rig.of(p).mark(com.modtek.surgery.Docking.Mark.COLLIDER));
        h.assertTrue(key(BodyForms.use(p, Form.SINGULARITY)).equals("ai.modtek.form.singularity.start"), "nao virou: " + BodyForms.check(p, Form.SINGULARITY));
        p.invulnerableTime = 0;
        float hp = p.getHealth();
        p.hurt(h.getLevel().damageSources().generic(), 10);
        h.assertTrue(p.getHealth() == hp, "a Singularidade se feriu");
        for (int i = 0; i < 40; i++) BodyForms.tick(p);
        h.assertTrue(z.getHealth() < z.getMaxHealth(), "nao triturou o inimigo");
        BodyForms.use(p, null);
        h.assertTrue(!z.isAlive() && BodyForms.of(p) == null, "nao implodiu");
        h.assertTrue(mine.isAlive() && mine.getHealth() == mine.getMaxHealth(), "a Singularidade engoliu o proprio corpo reserva");
        h.assertTrue(RobotBody.battery(p) == 0 && MetalReserve.get(chest(p)) == 0, "o poder maximo saiu barato");
        h.succeed();
    }

    // ------------------------------------------------------------------ enxame e reserva
    @GameTest(template = BOX, timeoutTicks = 200)
    public static void enxameLutaJunto(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3));
        h.getLevel().addFreshEntity(p);
        for (int i = 0; i < 4; i++) bot(h, new BlockPos(1 + i, 2, 5), p);
        h.assertTrue(key(Swarm.call(p)).equals("ai.modtek.swarm.on") && Swarm.of(p).size() == Swarm.MAX, "chamou " + Swarm.of(p).size());
        Swarm.dismiss(p);
        h.assertTrue(Swarm.of(p).isEmpty() && key(Swarm.dismiss(p)).equals("ai.modtek.swarm.none_on"), "nao dispensou");
        p.discard();
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void acordaNoCorpoReserva(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(1, 2, 1));
        p.getInventory().add(new ItemStack(Items.DIAMOND, 5));
        h.assertTrue(!Reserve.ready(p) && !Reserve.wake(p), "sem reserva a morte segue normal");
        AiAndroidEntity b = bot(h, new BlockPos(5, 2, 5), p);
        h.assertTrue(key(Reserve.toggle(p)).equals("ai.modtek.reserve.on") && b.reserve() && Reserve.ready(p), "nao marcou");
        h.assertTrue(Reserve.swap(p), "nao trocou");
        h.assertTrue(b.isRemoved() && RobotBody.battery(p) == 90_000 - Reserve.FE && PlayerBodyState.isSynthetic(p), "entrou errado: " + RobotBody.battery(p));
        h.assertTrue(p.distanceToSqr(h.absolutePos(new BlockPos(5, 2, 5)).getCenter()) < 3, "acordou no lugar errado");
        var left = h.getLevel().getEntitiesOfClass(AiAndroidEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(1, 2, 1))).inflate(1.5), x -> x.isOwner(p));
        h.assertTrue(left.size() == 1 && !Reserve.ready(p), "corpos caidos: " + left.size());
        int inside = 0;
        for (int i = 0; i < left.get(0).backpack().getContainerSize(); i++) if (left.get(0).backpack().getItem(i).is(Items.DIAMOND)) inside += left.get(0).backpack().getItem(i).getCount();
        h.assertTrue(inside + p.getInventory().countItem(Items.DIAMOND) == 5, "diamantes: " + inside + " no corpo caido, " + p.getInventory().countItem(Items.DIAMOND) + " no novo");
        h.succeed();
    }

    // ------------------------------------------------------------------ metas
    private static AiGoals.World world(long gen, Map<String, int[]> blocks, int trained) { return new AiGoals.World(gen, 0, blocks, 2, 64, 0, 1000, trained, null); }

    @GameTest(template = BOX)
    public static void iaEntendeMetas(GameTestHelper h) {
        String[] all = {"quero 10 mil FE/t|POWER 10000", "quero gerar 10.000 fe/t|POWER 10000", "minha meta é 1,5 milhão de FE/t|POWER 1500000", "i want 50k fe/t|POWER 50000", "quero chegar a 800 de energia|POWER 800",
                "minha meta é 2 MFE/t|POWER 2000000", "minha meta é treinar a v3|TRAIN 3", "my goal is to train v4|TRAIN 4", "minha meta é um terminal de ia|ITEM 1 modtek:ai_terminal", "como tá minha meta?|SHOW", "minhas metas|SHOW", "cancela a meta|DROP", "forget the goal|DROP"};
        for (String s : all) {
            String[] x = s.split("\\|");
            String got = AiGoals.hear(x[0]);
            h.assertTrue(got != null && got.trim().equals(x[1]), "'" + x[0] + "' virou " + got);
        }
        for (String s : new String[]{"quero uma turbina", "quanta energia eu tenho?", "liga o reator", "qual minha proxima meta", "quero fazer um androide", "quantos fe/t o reator gera", "não quero 10 mil fe/t", "desliga a usina 2"})
            h.assertTrue(AiGoals.hear(s) == null, "'" + s + "' nao e meta: " + AiGoals.hear(s));
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void metaViraPlanoEAcompanha(GameTestHelper h) {
        var ask = AiGoals.Ask.load("POWER 10000 ");
        var goal = new AiGoals.Goal(ask, AiGoals.plan(ask, world(500, Map.of(), 4)));
        h.assertTrue(goal.steps.size() == 5 && goal.next().check().startsWith("item modtek:"), "plano: " + goal.steps);
        String plant = goal.next().check().split(" ")[1];
        int n = Integer.parseInt(goal.next().check().split(" ")[2]);
        h.assertTrue(goal.second(world(500, Map.of(), 4)).isEmpty(), "avisou sem nada mudar");
        var say = goal.second(world(500, Map.of(plant, new int[]{n, 0}), 4));
        h.assertTrue(goal.done() == 2 && say.size() == 3, "montar deveria fechar duas etapas: " + goal.done() + " " + say.size());
        goal = AiGoals.Goal.load(goal.save());
        h.assertTrue(goal != null && goal.done() == 2 && goal.second(world(500, Map.of(plant, new int[]{n, 0}), 4)).isEmpty(), "ao recarregar repetiu o aviso");
        say = goal.second(world(12_000, Map.of(plant, new int[]{n, n}), 4));
        h.assertTrue(goal.won() && say.size() == 1 && key(say.get(0)).equals("ai.modtek.goal.won"), "nao fechou a meta: " + say);
        var train = AiGoals.plan(AiGoals.Ask.load("TRAIN 3 "), world(0, Map.of(), 1));
        h.assertTrue(train.size() >= 3 && train.get(train.size() - 1).check().equals("trained 3") && train.stream().anyMatch(s -> s.check().equals("trained 2")), "treino: " + train);
        h.assertTrue(AiGoals.Ask.load("LIXO") == null && AiGoals.Ask.load("ITEM x") == null, "texto estragado");
        h.succeed();
    }

    // ------------------------------------------------------------------ previsao
    @GameTest(template = BOX)
    public static void iaPreveQuandoAcaba(GameTestHelper h) {
        AiForecast f = new AiForecast();
        Component w = Component.literal("usina");
        int acid = 0;
        for (int s = 0; s <= 60; s++) {
            f.begin(s);
            f.see("a", w, "acid", 10_000 - s * 20);                                   // acaba em 500 s
            f.see("b", w, "plates", 100);                                             // parado
            f.see("c", w, "gas", 64 - s / 20);                                        // de 20 em 20 s
            f.end();
            AiForecast.Soon x = f.warn();
            if (x != null) h.assertTrue(x.stock().equals("acid") && s >= AiForecast.LOOK && ++acid == 1, "aviso errado: " + x + " em " + s);
        }
        var all = f.all();
        h.assertTrue(acid == 1 && all.size() == 2 && all.get(0).stock().equals("acid") && Math.abs(all.get(0).seconds() - 440) <= 2, "previsao: " + all);
        h.assertTrue(Math.abs(all.get(1).seconds() - 1220) <= 25, "gas em degraus: " + all.get(1));
        f.begin(61);
        f.see("a", w, "acid", 16_000);
        f.end();
        h.assertTrue(f.all().isEmpty(), "reabasteceu: a conta recomeca");
        for (int s = 62; s < 200; s++) {
            f.begin(s);
            f.see("a", w, "acid", Math.max(12_000, 16_000 - (s - 61) * 100));
            f.end();
        }
        h.assertTrue(f.all().isEmpty(), "parou de gastar e ela ainda preve");
        h.succeed();
    }

    // ------------------------------------------------------------------ memoria e versoes
    @GameTest(template = BOX)
    public static void iaLembraDaBase(GameTestHelper h) {
        AiMemorySavedData d = new AiMemorySavedData();
        h.assertTrue(key(AiPast.tell(d.past("n"), 9).get(0)).equals("ai.modtek.past.nothing") && AiPast.hello(d.past("n"), 9) == null, "inventou lembranca");
        h.assertTrue(AiPast.built(d, "n", "modtek:wind_turbine", 3) && !AiPast.built(d, "n", "modtek:wind_turbine", 5), "primeira vez so uma vez");
        for (int i = 0; i < 6; i++) AiPast.habit(d, "n", Effect.STOP_ONE, 6);
        AiPast.accident(d, "n", "heat", 7);
        d.record("n", Component.translatable("ai.modtek.log.offline"));
        d = AiMemorySavedData.load(d.save(new CompoundTag()));
        var tell = AiPast.tell(d.past("n"), 9);
        h.assertTrue(AiPast.style(d.past("n")).equals("commander") && tell.size() == 4 && tell.get(3).getString().contains("Wind") && tell.get(1).getString().contains("overheated"), "lembrancas: " + tell.stream().map(Component::getString).toList());
        h.assertTrue(AiPast.hello(d.past("n"), 9) != null && AiMemorySavedData.read(d.recent("n", 1).get(0)).getString().equals("The AI went offline."), "guardou errado: " + d.recent("n", 1));
        h.assertTrue(AiMemorySavedData.read("texto antigo").getString().equals("texto antigo") && AiMemorySavedData.read("{quebrado").getString().equals("{quebrado"), "mundo antigo");
        h.succeed();
    }

    /** v1 so responde, v2 lembra, v3 acha causas, v4 planeja e preve. */
    @GameTest(template = BOX)
    public static void cadaVersaoSabeMais(GameTestHelper h) {
        var s = com.modtek.datacenter.os.OsState.empty();
        Object[][] all = {{"o que você lembra?", 2, Effect.REMEMBER}, {"quero 10 mil fe/t", 4, Effect.SET_GOAL}, {"quanto tempo o ácido dura?", 4, Effect.FORECAST}, {"como tá a meta", 4, Effect.SHOW_GOAL}, {"do you remember?", 2, Effect.REMEMBER}};
        for (Object[] x : all) {
            int v = (int) x[1];
            h.assertTrue(AiAssistant.answerAll((String) x[0], v, s).get(0).effect() == x[2], "'" + x[0] + "' na v" + v + ": " + AiAssistant.answerAll((String) x[0], v, s).get(0).effect());
            h.assertTrue(AiAssistant.answerAll((String) x[0], v - 1, s).get(0).effect() == Effect.NONE, "'" + x[0] + "' antes da hora");
        }
        h.succeed();
    }

    /** No mundo: a meta fica no Terminal, sobrevive a salvar e pode ser cancelada. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void terminalGuardaAMeta(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at, ModBlocks.AI_TERMINAL.get());
        h.runAfterDelay(30, () -> {
            var t = (AiTerminalBlockEntity) h.getBlockEntity(at);
            var lines = t.setGoal(AiGoals.Ask.load("POWER 10000 "), null);
            h.assertTrue(t.goal() != null && lines.size() == t.goal().steps.size() + 1, "nao guardou");
            CompoundTag n = t.saveWithoutMetadata();
            t.dropGoal();
            h.assertTrue(t.goal() == null, "nao cancelou");
            t.load(n);
            h.assertTrue(t.goal() != null && t.goal().ask.amount() == 10_000, "nao voltou do disco");
            h.succeed();
        });
    }

    /** Nenhuma resposta da IA sai em portugues para quem joga em ingles. */
    @GameTest(template = BOX)
    public static void iaFalaIngles(GameTestHelper h) {
        List<String> bad = new java.util.ArrayList<>();
        for (AiPersonality p : AiPersonality.values()) for (String[] set : new String[][]{AiPhrases.FIRST, AiPhrases.FRESH, AiPhrases.UNSEEN}) for (String q : set) for (int v : new int[]{1, 4}) {
            for (var r : AiAssistant.answerAll(q.split("\\|")[0], v, DefeitosTests.state(4, List.of()), p)) for (Component c : r.lines()) {
                String t = c.getString();
                if (t.matches("(?s).*(?:[ãõ]|ção|\\bnão\\b|\\bvocê\\b|\\busina|\\bligar\\b|ai\\.modtek\\.|%s).*") && bad.size() < 8 && !bad.contains(t)) bad.add(t);
            }
        }
        h.assertTrue(bad.isEmpty(), bad.toString());
        h.succeed();
    }
}

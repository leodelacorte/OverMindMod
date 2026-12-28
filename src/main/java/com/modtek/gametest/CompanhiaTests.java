package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiAssistant;
import com.modtek.ai.AiCompanion;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.MarketData;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.surgery.PlayerBodyState;
import com.modtek.surgery.RobotBody;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** IA que fala, androide que aprende, corpos diferentes, mercado e correio. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CompanhiaTests {
    private static final String BOX = "caixa_teste";

    private CompanhiaTests() {}

    // ------------------------------------------------------------------ IA
    private static AiCompanion.Facts facts(int stopped, long gen, int draw) {
        return new AiCompanion.Facts(2, 3, stopped, "Turbina", gen, draw, true, 1, 1, false, false, false, 40);
    }

    /** Avisa de usina parada e de queda na hora, comemora recorde, e nao vira tagarela. */
    @GameTest(template = BOX)
    public static void iaComentaSemTagarelar(GameTestHelper h) {
        AiCompanion c = new AiCompanion();
        for (int i = 0; i < 100; i++) h.assertTrue(c.second(facts(0, 1_000, 500)) == null, "falou sem motivo no segundo " + i);
        AiCompanion.Line l = c.second(facts(1, 900, 500));
        h.assertTrue(l != null && l.topic().equals("plant_stopped"), "nao viu a usina parar");
        h.assertTrue(c.second(facts(2, 900, 500)) == null, "repetiu o aviso sem esperar");
        for (int i = 0; i < 70; i++) c.second(facts(2, 900, 500));
        l = c.second(facts(2, 100, 500));
        h.assertTrue(l != null && l.topic().equals("power_drop"), "nao viu a queda de energia");
        for (int i = 0; i < 200; i++) c.second(facts(2, 900, 500));
        l = c.second(facts(2, 5_000, 500));
        h.assertTrue(l != null && l.topic().equals("record"), "nao comemorou o recorde");
        int said = 0;
        AiCompanion quiet = new AiCompanion();
        for (int i = 0; i < 3_600; i++) if (quiet.second(facts(0, 900_000, 500)) != null) said++;
        h.assertTrue(said >= 3 && said <= 5, "em uma hora calma falou " + said + " vezes");
        h.assertTrue(AiCompanion.ideas(facts(0, 60_000, 500)).stream().anyMatch(i -> i.topic().equals("accelerator")), "sobra energia e nao sugeriu o Acelerador");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void iaEntendePedidoDeSugestao(GameTestHelper h) {
        var s = DefeitosTests.state(3, List.of());
        for (String q : new String[]{"o que eu faço agora?", "me dá uma ideia", "sugere um projeto", "what should I do?"})
            h.assertTrue(AiAssistant.answer(q, 2, s).effect() == AiAssistant.Effect.SUGGEST, "nao entendeu: " + q);
        h.assertTrue(AiAssistant.answer("fica quieta", 2, s).effect() == AiAssistant.Effect.QUIET && AiAssistant.answer("pode falar", 2, s).effect() == AiAssistant.Effect.TALK, "silencio");
        h.assertTrue(AiAssistant.answer("desliga tudo", 3, s).effect() == AiAssistant.Effect.STOP_ALL, "quebrou os comandos antigos");
        h.succeed();
    }

    // ------------------------------------------------------------------ androide
    /** Trabalha, sobe de nivel, ganha a habilidade e leva o que sabe no Drive e no disco. */
    @GameTest(template = BOX)
    public static void androideAprendeTrabalhando(GameTestHelper h) {
        AiAndroidEntity bot = h.spawn(ModEntities.AI_ANDROID.get(), new BlockPos(6, 2, 6));
        bot.applyIdentity("Aprendiz", 2, AiPersonality.ANALYST, -1, -1, null);
        bot.setMode(AiAndroidEntity.MODE_FARM);
        bot.setEnergy(AiAndroidEntity.MAX_ENERGY);
        h.setBlock(new BlockPos(7, 1, 7), Blocks.FARMLAND);
        BlockPos crop = new BlockPos(7, 2, 7);
        for (int i = 0; i < 120; i++) {
            h.setBlock(crop, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
            h.assertTrue(bot.harvestNearbyCrop(), "nao colheu");
            bot.backpack().clearContent();
        }
        h.assertTrue(bot.xp() >= 120 && bot.skillLevel() == 3 && bot.skilled(), "120 colheitas deram nivel " + bot.skillLevel());
        CompoundTag t = new CompoundTag();
        bot.addAdditionalSaveData(t);
        AiAndroidEntity copy = h.spawn(ModEntities.AI_ANDROID.get(), new BlockPos(3, 2, 3));
        copy.readAdditionalSaveData(t);
        h.assertTrue(copy.skillLevel() == 3, "esqueceu ao salvar");
        ItemStack drive = new ItemStack(ModItems.NEURAL_DRIVE.get());
        com.modtek.robotics.NeuralDriveItem.writeXp(drive, bot.xp());
        h.assertTrue(com.modtek.robotics.NeuralDriveItem.xp(drive) == bot.xp(), "o Drive esqueceu");
        bot.learn(1_000_000);
        h.assertTrue(bot.skillLevel() == AiAndroidEntity.MAX_LEVEL && bot.levelProgress() == 1f, "passou do nivel maximo");
        h.succeed();
    }

    // ------------------------------------------------------------------ corpos
    /** O robo gasta e recarrega bateria, nao se envenena e nao come; vazio fica lento, mas vivo. */
    @GameTest(template = BOX)
    public static void corpoRoboticoViveDeBateria(GameTestHelper h) {
        ServerPlayer p = DiversaoTests.player(h);
        PlayerBodyState.enterBody(p, "test:robo");
        h.assertTrue(RobotBody.battery(p) == RobotBody.CAPACITY, "corpo novo deveria vir cheio");
        for (int i = 0; i < 10; i++) RobotBody.second(p);
        h.assertTrue(RobotBody.battery(p) == RobotBody.CAPACITY - 10 * RobotBody.IDLE, "consumo errado: " + RobotBody.battery(p));
        h.assertTrue(!p.canBeAffected(new MobEffectInstance(MobEffects.POISON, 100)) || !p.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "envenenou o robo");
        p.setHealth(10);
        p.tickCount = 200;
        RobotBody.second(p);
        h.assertTrue(p.getHealth() == 11, "nao se consertou");
        p.setHealth(p.getMaxHealth());
        RobotBody.setBattery(p, 5);
        RobotBody.second(p);
        h.assertTrue(RobotBody.battery(p) == 0 && !RobotBody.powered(p) && p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && p.isAlive(), "bateria vazia");
        BlockPos cube = new BlockPos(6, 2, 2);
        h.setBlock(cube, ModBlocks.ENERGY_CUBE_T1.get());
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values())
            h.getBlockEntity(cube).getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, d).ifPresent(e -> e.receiveEnergy(5_000, false));
        RobotBody.second(p);
        h.assertTrue(RobotBody.battery(p) > 0, "nao recarregou no cubo");
        PlayerBodyState.exitBody(p);
        h.assertTrue(RobotBody.powered(p), "humano nao depende de bateria");
        h.succeed();
    }

    // ------------------------------------------------------------------ mercado e correio
    /** Nada se duplica nem se perde: anuncio guarda o item, troca vira encomenda, tudo sobrevive ao disco. */
    @GameTest(template = BOX)
    public static void mercadoTrocaSemPerderNada(GameTestHelper h) {
        MarketData m = new MarketData();
        ServerPlayer a = DiversaoTests.player(h), b = DiversaoTests.player(h);
        h.assertTrue(m.sell(a).equals("hands"), "anunciou o nada");
        a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 3));
        a.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.GOLD_INGOT, 10));
        h.assertTrue(m.sell(a).equals("listed") && a.getMainHandItem().isEmpty() && a.getOffhandItem().getCount() == 10, "o anuncio nao guardou o item");
        int id = m.offers().get(0).id();
        b.getInventory().add(new ItemStack(Items.GOLD_INGOT, 9));
        h.assertTrue(m.buy(b, id).equals("poor") && b.getInventory().countItem(Items.GOLD_INGOT) == 9, "comprou sem pagar");
        b.getInventory().add(new ItemStack(Items.GOLD_INGOT, 5));
        h.assertTrue(m.buy(b, id).equals("bought") && b.getInventory().countItem(Items.GOLD_INGOT) == 4, "cobrou errado");
        h.assertTrue(m.buy(b, id).equals("gone") && m.offers().isEmpty(), "vendeu duas vezes");
        m = MarketData.load(m.save(new CompoundTag()));
        h.assertTrue(m.waiting(a.getUUID()) == 1 && m.waiting(b.getUUID()) == 1, "a encomenda sumiu do disco");
        m.deliver(a);
        m.deliver(b);
        m.deliver(b);
        h.assertTrue(b.getInventory().countItem(Items.DIAMOND) == 3 && a.getInventory().countItem(Items.GOLD_INGOT) == 20, "entrega errada");
        a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 1));
        for (int i = 0; i < 12; i++) {
            m.sell(a);
            a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 1));
        }
        h.assertTrue(m.offers().size() == MarketData.PER_PLAYER, "passou do limite: " + m.offers().size());
        h.assertTrue(m.buy(a, m.offers().get(0).id()).equals("canceled") && m.offers().size() == MarketData.PER_PLAYER - 1, "nao deu para retirar");
        h.succeed();
    }

    /** O drone sai sozinho, acha o jogador, entrega uma vez e vai embora. */
    @GameTest(template = BOX, timeoutTicks = 400)
    public static void droneEntregaACompra(GameTestHelper h) {
        ServerPlayer p = DiversaoTests.player(h);
        var online = QuedasTests.online(h);
        online.put(p.getUUID(), p);
        MarketData m = MarketData.get(h.getLevel().getServer());
        m.send(p.getUUID(), new ItemStack(Items.DIAMOND, 3));
        h.succeedWhen(() -> {
            h.assertTrue(p.getInventory().countItem(Items.DIAMOND) == 3 && m.waiting(p.getUUID()) == 0, "o drone nao entregou");
            online.remove(p.getUUID());
        });
    }

    @GameTest(template = BOX)
    public static void correioChegaEFicaGuardado(GameTestHelper h) {
        MarketData m = new MarketData();
        ServerPlayer a = DiversaoTests.player(h);
        h.assertTrue(m.write(a, "ninguem oi").equals("mail_unknown") && m.write(a, "oi").equals("mail_help"), "destino errado");
        m.know(a);
        for (int i = 0; i < 30; i++) h.assertTrue(m.write(a, "Alegre: recado " + i).equals("mail_sent"), "nao enviou");
        List<String> box = MarketData.load(m.save(new CompoundTag())).view(a).mail();
        h.assertTrue(box.size() == MarketData.MAX_MAIL && box.get(box.size() - 1).equals("alegre: recado 29"), "caixa errada: " + box.size());
        h.succeed();
    }

    /** Toda maquina com tela abre uma pagina do manual que existe. */
    @GameTest(template = BOX)
    public static void manualTemPaginaDeCadaMaquina(GameTestHelper h) {
        for (String id : List.of("peltier_generator", "wind_turbine", "piezo_generator", "induction_furnace", "cnc_lathe", "arc_cutter", "resonant_hammer", "engineering_workbench",
                "mechanical_arm", "mechanical_drill", "mechanical_saw", "mechanical_harvester", "leaching_vat", "acid_recycler", "cryo_plant", "datacenter_rack", "ai_terminal", "os",
                "surgical_chamber", "drone_dock", "holo_projector", "android_chassis", "supercritical", "electrochem", "arc_reactor", "crystallizer", "accelerator")) {
            int page = com.modtek.core.guide.client.GuidePages.of(id);
            h.assertTrue(page > 1 && page <= com.modtek.core.guide.GeneratorManualItem.PAGES, id + " sem pagina no manual");
        }
        h.succeed();
    }
}

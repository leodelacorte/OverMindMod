package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.builder.AiBlueprintLibrary;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.BodyOrders;
import com.modtek.robotics.BodyTask;
import com.modtek.robotics.MineJob;
import com.modtek.surgery.BodyMind;
import com.modtek.surgery.BodyPilot;
import com.modtek.surgery.BodyUnit;
import com.modtek.surgery.PlayerBodyState;
import com.modtek.surgery.RobotBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;

/** Fase 3 do corpo: piloto automatico, copiloto, reflexos, aprendizado e a base pelo visor. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class IaNoCorpoTests {
    private static final String BOX = "caixa_teste";

    private IaNoCorpoTests() {}

    private static ServerPlayer robot(GameTestHelper h, BlockPos at, int version) {
        ServerPlayer p = PoderesTests.player(h, at);
        PlayerBodyState.enterBody(p, null);
        BodyUnit.of(p).putInt("AiVersion", version);
        RobotBody.setBattery(p, 90_000);
        return p;
    }

    private static AiAndroidEntity bot(GameTestHelper h, BlockPos at, BodyTask.Kind kind, BlockPos goal, String plan, boolean free) {
        AiAndroidEntity b = h.spawn(ModEntities.AI_ANDROID.get(), at);
        b.applyIdentity("Aurora", 4, AiPersonality.ANALYST, -1, -1, null);
        b.setEnergy(AiAndroidEntity.MAX_ENERGY);
        b.setTask(new BodyTask(kind, h.absolutePos(goal), plan, Direction.SOUTH, free));
        return b;
    }

    private static void floor(GameTestHelper h) { for (int x = 0; x < 19; x++) for (int z = 0; z < 19; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }

    private static Mob mob(GameTestHelper h, EntityType<? extends Mob> type, BlockPos at) {
        Mob z = h.spawn(type, at);
        z.setNoAi(true);
        return z;
    }

    @GameTest(template = BOX)
    public static void entendeTarefas(GameTestHelper h) {
        Object[][] yes = {{"vai para casa", BodyTask.Kind.HOME}, {"IA, me leva pra base", BodyTask.Kind.HOME}, {"volta para casa", BodyTask.Kind.HOME}, {"go home", BodyTask.Kind.HOME}, {"limpa a área", BodyTask.Kind.FIGHT},
                {"mata todos os monstros", BodyTask.Kind.FIGHT}, {"colhe tudo", BodyTask.Kind.FARM}, {"faz uma ronda", BodyTask.Kind.FACTORY}, {"cuida da fábrica", BodyTask.Kind.FACTORY}, {"construa uma cabana", BodyTask.Kind.BUILD}, {"build a tower", BodyTask.Kind.BUILD}};
        for (Object[] y : yes) {
            var o = BodyOrders.parse((String) y[0]);
            h.assertTrue(o != null && o.task() == y[1], "'" + y[0] + "' virou " + o);
        }
        h.assertTrue(BodyOrders.parse("constroi uma fazenda de trigo").plan().equals("farm_trigo") && BodyOrders.parse("construa uma casa").plan().equals("casa_moderna"), "planta errada");
        for (String s : new String[]{"como construo uma casa?", "onde fica a base", "liga o reator", "volta", "colhe"}) h.assertTrue(BodyOrders.parse(s) == null || BodyOrders.parse(s).task() == null, "'" + s + "' virou tarefa");
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3), 3);
        h.assertTrue(!BodyOrders.hear(p, "construa uma cabana", x -> { }), "no PC a obra e dos drones");
        h.succeed();
    }

    /** Voa por cima de um muro ate a casa e o controle volta para o jogador. */
    @GameTest(template = BOX, timeoutTicks = 500)
    public static void pilotoLevaParaCasa(GameTestHelper h) {
        floor(h);
        for (int x = 0; x < 19; x++) for (int y = 2; y < 7; y++) h.setBlock(new BlockPos(x, y, 9), Blocks.STONE);
        BlockPos home = new BlockPos(9, 2, 15);
        AiAndroidEntity b = bot(h, new BlockPos(9, 2, 3), BodyTask.Kind.HOME, home, "", false);
        BodyTask t = b.task();
        h.succeedWhen(() -> h.assertTrue(t.end().equals("done") && b.task() == null && !b.isNoGravity() && b.distanceToSqr(h.absolutePos(home).getCenter()) < 9, "parou em " + h.relativePos(b.blockPosition()) + " fim=" + t.end()));
    }

    @GameTest(template = BOX, timeoutTicks = 700)
    public static void limpaAArea(GameTestHelper h) {
        floor(h);
        Mob a = mob(h, EntityType.HUSK, new BlockPos(14, 2, 14)), c = mob(h, EntityType.HUSK, new BlockPos(4, 2, 14)), cow = mob(h, EntityType.COW, new BlockPos(9, 2, 9));
        AiAndroidEntity b = bot(h, new BlockPos(3, 2, 3), BodyTask.Kind.FIGHT, new BlockPos(9, 2, 9), "", false);
        BodyTask t = b.task();
        h.succeedWhen(() -> h.assertTrue(t.end().equals("done") && t.count() == 2 && !a.isAlive() && !c.isAlive() && cow.isAlive(), "abateu " + t.count() + " fim=" + t.end()));
    }

    @GameTest(template = BOX, timeoutTicks = 700)
    public static void colheEReplanta(GameTestHelper h) {
        floor(h);
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        for (int x = 3; x < 19; x += 4) h.setBlock(new BlockPos(x, 1, 13), Blocks.GLOWSTONE);        // sem luz o trigo cai
        BlockPos[] ripe = {new BlockPos(12, 2, 12), new BlockPos(13, 2, 12), new BlockPos(5, 2, 14)};
        BlockPos young = new BlockPos(14, 2, 12);
        for (BlockPos q : ripe) h.setBlock(q.below(), Blocks.FARMLAND);
        h.setBlock(young.below(), Blocks.FARMLAND);
        h.runAfterDelay(20, () -> {
            for (BlockPos q : ripe) h.setBlock(q, wheat.getStateForAge(7));
            h.setBlock(young, wheat.getStateForAge(2));
            for (BlockPos q : ripe) h.assertTrue(h.getBlockState(q).is(Blocks.WHEAT), "o trigo do teste caiu");
            harvestAll(h, wheat, ripe, young);
        });
    }

    private static void harvestAll(GameTestHelper h, CropBlock wheat, BlockPos[] ripe, BlockPos young) {
        AiAndroidEntity b = bot(h, new BlockPos(3, 2, 3), BodyTask.Kind.FARM, new BlockPos(9, 2, 9), "", false);
        BodyTask t = b.task();
        h.succeedWhen(() -> {
            h.assertTrue(t.end().equals("done") && t.count() == 3 && b.backpack().countItem(Items.WHEAT) == 3, "colheu " + t.count() + " fim=" + t.end());
            for (BlockPos q : ripe) h.assertTrue(h.getBlockState(q).is(Blocks.WHEAT) && !wheat.isMaxAge(h.getBlockState(q)) && h.getBlockState(q.below()).is(Blocks.FARMLAND), "nao replantou, ou pisou");
            h.assertTrue(h.getBlockState(young).is(Blocks.WHEAT), "estragou o broto");
        });
    }

    /** A ronda para em cada maquina; bau do jogador nao e maquina e fica como esta. */
    @GameTest(template = BOX, timeoutTicks = 700)
    public static void rondaVisitaAsMaquinas(GameTestHelper h) {
        floor(h);
        h.setBlock(new BlockPos(14, 2, 14), ModBlocks.DRONE_DOCK.get());
        h.setBlock(new BlockPos(5, 2, 14), ModBlocks.LASER_QUARRY.get());
        h.setBlock(new BlockPos(9, 2, 9), Blocks.CHEST);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.setDamageValue(50);
        ((net.minecraft.world.level.block.entity.ChestBlockEntity) h.getBlockEntity(new BlockPos(9, 2, 9))).setItem(0, pick);
        AiAndroidEntity b = bot(h, new BlockPos(3, 2, 3), BodyTask.Kind.FACTORY, new BlockPos(9, 2, 9), "", false);
        BodyTask t = b.task();
        h.succeedWhen(() -> {
            h.assertTrue(t.end().equals("done") && t.count() >= 2, "viu " + t.count() + " fim=" + t.end());
            h.assertTrue(((net.minecraft.world.level.block.entity.ChestBlockEntity) h.getBlockEntity(new BlockPos(9, 2, 9))).getItem(0).getDamageValue() == 50, "mexeu no bau");
        });
    }

    /** Constroi com o material da mochila, gasta tudo certo e nao comeca em cima de construcao. */
    @GameTest(template = BOX, timeoutTicks = 1200)
    public static void constroiComOMaterial(GameTestHelper h) {
        floor(h);
        var bp = AiBlueprintLibrary.byId("farm_pedra");
        BlockPos at = new BlockPos(9, 2, 9);
        var need = BodyTask.missing(h.getLevel(), bp, h.absolutePos(at), Direction.SOUTH, List.of());
        h.assertTrue(need != null && need.getOrDefault(Items.COBBLESTONE, 0) >= 25, "conta do material: " + need);
        AiAndroidEntity b = bot(h, new BlockPos(3, 2, 3), BodyTask.Kind.BUILD, at, bp.id(), false);
        need.forEach((i, n) -> b.addToBackpack(new ItemStack(i, n)));
        BodyTask t = b.task();
        h.succeedWhen(() -> {
            h.assertTrue(t.end().equals("done"), "fim=" + t.end() + " postos=" + t.count());
            for (var pl : bp.blocks()) if (pl.state().is(ModBlocks.MECHANICAL_DRILL.get()) || pl.state().is(Blocks.CHEST))
                h.assertTrue(h.getLevel().getBlockState(h.absolutePos(at).offset(AiBlueprintLibrary.rotateOffset(pl.offset(), Direction.SOUTH))).is(pl.state().getBlock()), "faltou " + pl.state());
            for (int i = 0; i < b.backpack().getContainerSize(); i++) h.assertTrue(b.backpack().getItem(i).isEmpty(), "sobrou material");
            h.assertTrue(BodyTask.missing(h.getLevel(), AiBlueprintLibrary.byId("casa_madeira"), h.absolutePos(at), Direction.SOUTH, List.of()) == null, "aceitou obra em cima do bau");
        });
    }

    /** Dentro do corpo: sem material ela diz o que falta e nao assume; com tarefa, assume. */
    @GameTest(template = BOX)
    public static void painelMandaNoCorpo(GameTestHelper h) {
        floor(h);
        ServerPlayer p = robot(h, new BlockPos(4, 2, 4), 4);
        h.assertTrue(BodyOrders.hear(p, "construa um gerador de pedra", x -> { }, true) && !BodyPilot.active(p), "comecou sem material");
        h.assertTrue(BodyOrders.hear(p, "limpa a area", x -> { }, true) && BodyPilot.active(p) && BodyPilot.body(p).task() != null, "nao assumiu");
        CompoundTag t = new CompoundTag();
        BodyPilot.body(p).addAdditionalSaveData(t);
        AiAndroidEntity copy = ModEntities.AI_ANDROID.get().create(h.getLevel());
        copy.readAdditionalSaveData(t);
        h.assertTrue(copy.task() != null && copy.task().kind == BodyTask.Kind.FIGHT, "o disco esqueceu a tarefa");
        BodyPilot.stop(p, null);
        h.assertTrue(!BodyPilot.active(p) && !p.getPersistentData().getCompound("ModTekBodyUnit").contains("Task"), "a tarefa ficou presa no corpo");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void avisaESugere(GameTestHelper h) {
        floor(h);
        ServerPlayer p = robot(h, new BlockPos(9, 2, 9), 4);
        h.assertTrue(BodyMind.warning(p, 10) == null, "avisou a toa");
        h.assertTrue(BodyMind.warning(p, 2_000).topic().equals("battery_time"), "nao viu a bateria acabando");
        p.setHealth(p.getMaxHealth() * .2f);
        h.assertTrue(BodyMind.warning(p, 0).topic().equals("health"), "nao viu a vida");
        p.setHealth(p.getMaxHealth());
        Mob back = mob(h, EntityType.HUSK, new BlockPos(9, 2, 5));                                   // o jogador olha para o sul
        back.setTarget(p);
        h.assertTrue(BodyMind.warning(p, 0).topic().equals("behind"), "nao viu quem vem por tras");
        for (int i = 0; i < 4; i++) mob(h, EntityType.HUSK, new BlockPos(4 + 2 * i, 2, 14));
        var idea = BodyMind.idea(p, new HashMap<>(), 0);
        h.assertTrue(idea.topic().equals("clear") && idea.offer().task() == BodyTask.Kind.FIGHT, "ideia " + idea);
        BodyMind.offer(p, idea);
        BodyMind.talk(p, "sim");
        h.assertTrue(BodyPilot.active(p) && BodyPilot.body(p).task().kind == BodyTask.Kind.FIGHT, "o sim nao valeu");
        BodyPilot.stop(p, null);
        h.assertTrue(!BodyMind.accept(p), "aceitou duas vezes");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void reflexosPorVersao(GameTestHelper h) {
        floor(h);
        ServerPlayer p = robot(h, new BlockPos(4, 2, 4), 2);
        h.assertTrue(BodyMind.waiting(p, BodyMind.Reflex.DODGE) == 0 && BodyMind.waiting(p, BodyMind.Reflex.COUNTER) == -1, "versao errada");
        var arrow = EntityType.ARROW.create(h.getLevel());
        arrow.setDeltaMovement(1, 0, 0);
        var hit = new ProjectileImpactEvent(arrow, new EntityHitResult(p));
        BodyMind.onShot(hit);
        h.assertTrue(hit.isCanceled() && BodyMind.waiting(p, BodyMind.Reflex.DODGE) > 0 && Math.abs(p.getDeltaMovement().z) > .5, "nao desviou");
        Mob z = mob(h, EntityType.HUSK, new BlockPos(5, 2, 4));
        var blow = new net.minecraftforge.event.entity.living.LivingHurtEvent(p, h.getLevel().damageSources().mobAttack(z), 4);
        BodyMind.onHurt(blow);
        h.assertTrue(z.getHealth() == z.getMaxHealth(), "v2 nao tem contragolpe");
        BodyUnit.of(p).putInt("AiVersion", 4);
        BodyMind.onHurt(blow);
        h.assertTrue(z.getHealth() < z.getMaxHealth(), "v4 deveria devolver o golpe");
        p.setHealth(6);
        var last = new net.minecraftforge.event.entity.living.LivingDamageEvent(p, h.getLevel().damageSources().mobAttack(z), 50);
        BodyMind.onDamage(last);
        h.assertTrue(last.getAmount() == 4, "nao segurou o golpe final: " + last.getAmount());
        last.setAmount(50);
        BodyMind.onDamage(last);
        h.assertTrue(last.getAmount() == 50, "segurou duas vezes seguidas");
        BodyMind.mind(p).putBoolean("NoReflex", true);
        h.assertTrue(BodyMind.waiting(p, BodyMind.Reflex.LAVA) == -1, "desligado ainda reage");
        h.succeed();
    }

    /** O que aprende fica no corpo quando a mente sai, e aumenta o dano. */
    @GameTest(template = BOX)
    public static void aprendeEGuardaNoCorpo(GameTestHelper h) {
        floor(h);
        ServerPlayer p = robot(h, new BlockPos(4, 2, 4), 1);
        for (int i = 0; i < 10; i++) {
            Mob z = mob(h, EntityType.HUSK, new BlockPos(8, 2, 8));
            z.hurt(p.damageSources().playerAttack(p), 500);
        }
        for (int i = 0; i < 16; i++) BodyMind.mined(p, MineJob.Ore.IRON);
        h.assertTrue(BodyMind.mind(p).getCompound("Foes").getInt("minecraft:husk") == 10 && BodyMind.favorite(BodyMind.mind(p)) == MineJob.Ore.IRON, "nao contou: " + BodyMind.mind(p));
        h.assertTrue(BodyUnit.of(p).getInt("Xp") == 50, "experiencia " + BodyUnit.of(p).getInt("Xp"));
        Mob z = mob(h, EntityType.HUSK, new BlockPos(8, 2, 8));
        var blow = new net.minecraftforge.event.entity.living.LivingHurtEvent(z, p.damageSources().playerAttack(p), 100);
        BodyMind.onHurt(blow);
        h.assertTrue(Math.abs(blow.getAmount() - 103) < .01, "bonus " + blow.getAmount());
        AiAndroidEntity b = BodyUnit.leave(p, p.position(), 0);
        h.assertTrue(b.mind().getCompound("Foes").getInt("minecraft:husk") == 10 && BodyMind.oreSpeed(b, MineJob.Ore.IRON) > 1, "o corpo esqueceu");
        h.assertTrue(BodyMind.mind(p) == null, "o humano ficou com a memoria");
        h.succeed();
    }

    /** Estoque da Estacao de Drone e do bau encostado: vai so o que existe, gasta a energia dela, e a encomenda fica no nome do jogador. */
    @GameTest(template = BOX, timeoutTicks = 400)
    public static void baseMandaPorDrone(GameTestHelper h) {
        floor(h);
        ServerPlayer p = robot(h, new BlockPos(4, 2, 4), 4);
        h.assertTrue("no_signal".equals(com.modtek.surgery.BodyBase.fetch(p, "minecraft:iron_ingot", 64)), "entregou sem rede");
        BlockPos at = new BlockPos(9, 2, 9);
        h.setBlock(at, ModBlocks.AI_TERMINAL.get());
        h.setBlock(at.east(), ModBlocks.DRONE_DOCK.get());
        h.setBlock(at.east(2), Blocks.CHEST);
        ((net.minecraft.world.level.block.entity.ChestBlockEntity) h.getBlockEntity(at.east(2))).setItem(0, new ItemStack(Items.IRON_INGOT, 40));
        var dock = (com.modtek.robotics.DroneDockBlockEntity) h.getBlockEntity(at.east());
        var net = com.modtek.ai.ModNetworkSavedData.get(h.getLevel().getServer());
        String dim = h.getLevel().dimension().location().toString();
        long pos = h.absolutePos(at).asLong();
        net.put(new com.modtek.ai.ModNetworkSavedData.Entry("base", 3, dim, pos, true, true, new long[0]));
        net.setOwner(dim, pos, p.getUUID());
        var view = com.modtek.surgery.BodyBase.view(p);
        h.assertTrue(view.getInt("Docks") == 1 && view.getList("Items", 10).getCompound(0).getInt("N") == 40, "visao: " + view);
        h.assertTrue("dock_power".equals(com.modtek.surgery.BodyBase.fetch(p, "minecraft:iron_ingot", 64)), "voou sem carga");
        dock.energy().receiveEnergy(50_000, false);
        int fe = dock.energy().getEnergyStored();
        h.assertTrue(com.modtek.surgery.BodyBase.fetch(p, "minecraft:iron_ingot", 64) == null && dock.energy().getEnergyStored() == fe - 5_000, "nao enviou");
        h.assertTrue(com.modtek.ai.MarketData.get(p.server).waiting(p.getUUID()) == 1 && "gone".equals(com.modtek.surgery.BodyBase.fetch(p, "minecraft:iron_ingot", 64)), "encomenda errada");
        com.modtek.ai.MarketData.get(p.server).deliver(p);
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT) == 40, "chegou " + p.getInventory().countItem(Items.IRON_INGOT));
        h.succeed();
    }
}

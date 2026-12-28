package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.PersonalityChipItem;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.AndroidMenu;
import com.modtek.robotics.BodyOrders;
import com.modtek.robotics.MineJob;
import com.modtek.surgery.AdvancedSurgeryStationBlockEntity;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** O corpo robotico e um so: o jogador e a IA se revezam nele, e a IA sabe trabalhar sozinha. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CorpoUnicoTests {
    private static final String BOX = "caixa_teste";

    private CorpoUnicoTests() {}

    private static AiAndroidEntity body(GameTestHelper h, BlockPos at, ServerPlayer owner, int version) {
        AiAndroidEntity b = h.spawn(ModEntities.AI_ANDROID.get(), at);
        b.applyIdentity("Aurora", version, AiPersonality.SENTINEL, -1, -1, owner == null ? null : owner.getUUID());
        b.setEnergy(AiAndroidEntity.MAX_ENERGY);
        return b;
    }

    private static int count(AiAndroidEntity b, Item i) { return b.backpack().countItem(i); }

    /** Bloco de pedra com um tunel de partida em (3, 3, 3); o corpo cava para o sul. */
    private static AiAndroidEntity cave(GameTestHelper h, int version) {
        for (int x = 1; x < 18; x++) for (int z = 1; z < 18; z++) for (int y = 1; y < 8; y++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        BlockPos at = new BlockPos(3, 3, 3);
        h.setBlock(at, Blocks.AIR);
        h.setBlock(at.above(), Blocks.AIR);
        return body(h, at, null, version);
    }

    private static MineJob job(GameTestHelper h, AiAndroidEntity b, MineJob.Ore ore, int n) {
        BlockPos at = h.absolutePos(new BlockPos(3, 3, 3));
        MineJob j = new MineJob(ore, n, at, Direction.SOUTH, h.getLevel().getMinBuildHeight());
        j.layer(at.getY());
        b.setJob(j);
        return j;
    }

    /** Acha o veio fora do alcance inicial do sensor, cava, guarda na mochila e volta para onde saiu. */
    @GameTest(template = BOX, timeoutTicks = 1200)
    public static void corpoMineraDiamanteEVolta(GameTestHelper h) {
        AiAndroidEntity b = cave(h, 2);
        h.setBlock(new BlockPos(5, 4, 12), Blocks.DIAMOND_ORE);
        h.setBlock(new BlockPos(5, 3, 12), Blocks.DIAMOND_ORE);
        MineJob j = job(h, b, MineJob.Ore.DIAMOND, 2);
        h.succeedWhen(() -> {
            h.assertTrue(b.job() == null, "ainda trabalhando: " + j.phase() + " " + j.got() + " em " + h.relativePos(b.blockPosition()));
            h.assertTrue(j.end().equals("got") && count(b, Items.DIAMOND) >= 2, "fim " + j.end() + ", diamantes " + count(b, Items.DIAMOND));
            h.assertTrue(b.blockPosition().distManhattan(h.absolutePos(new BlockPos(3, 3, 3))) <= 2, "nao voltou: " + h.relativePos(b.blockPosition()));
        });
    }

    /** Lava no caminho: nenhum bloco que segura a lava e quebrado; ele desvia e acha o diamante do outro lado. */
    @GameTest(template = BOX, timeoutTicks = 2400)
    public static void corpoFogeDaLava(GameTestHelper h) {
        AiAndroidEntity b = cave(h, 2);
        for (int x = 2; x < 5; x++) for (int y = 2; y < 6; y++) h.setBlock(new BlockPos(x, y, 8), Blocks.LAVA);
        for (int i = 0; i < 19; i++) for (int y = 1; y < 8; y++) for (BlockPos q : new BlockPos[]{new BlockPos(i, y, 0), new BlockPos(i, y, 18), new BlockPos(0, y, i), new BlockPos(18, y, i)})
            h.setBlock(q, Blocks.BEDROCK);                                                       // sem isto ele sai cavando para dentro do teste vizinho
        h.setBlock(new BlockPos(12, 3, 5), Blocks.DIAMOND_ORE);
        MineJob j = job(h, b, MineJob.Ore.DIAMOND, 1);
        h.onEachTick(() -> {
            h.assertTrue(!b.isInLava(), "o corpo entrou na lava");
            for (BlockPos p : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(6, 6, 6)))
                h.assertTrue(!h.getBlockState(p).is(Blocks.LAVA), "a lava vazou para " + p);
        });
        h.succeedWhen(() -> h.assertTrue(b.job() == null && j.end().equals("got"), "ainda " + j.phase() + " fim=" + j.end() + " em " + h.relativePos(b.blockPosition())));
    }

    /** Monstro no caminho: mata e termina o servico. */
    @GameTest(template = BOX, timeoutTicks = 1600)
    public static void corpoMataMonstroEContinua(GameTestHelper h) {
        AiAndroidEntity b = cave(h, 3);
        for (int z = 4; z < 9; z++) for (int y = 3; y < 5; y++) h.setBlock(new BlockPos(3, y, z), Blocks.AIR);
        var zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 3, 7));
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        h.setBlock(new BlockPos(3, 3, 12), Blocks.DIAMOND_ORE);
        MineJob j = job(h, b, MineJob.Ore.DIAMOND, 1);
        h.succeedWhen(() -> h.assertTrue(!zombie.isAlive() && b.isAlive() && b.job() == null && j.end().equals("got"), "zumbi vivo=" + zombie.isAlive() + " " + j.phase() + " " + j.end()));
    }

    /** Forte demais ou com pouca vida: larga o servico e volta. */
    @GameTest(template = BOX, timeoutTicks = 400)
    public static void corpoFogeDoQueNaoVence(GameTestHelper h) {
        AiAndroidEntity b = cave(h, 2);
        MineJob j = job(h, b, MineJob.Ore.DIAMOND, 1);
        h.runAfterDelay(60, () -> b.setHealth(8));
        h.succeedWhen(() -> h.assertTrue(j.end().equals("hurt") && b.job() == null, "fim " + j.end() + " " + j.phase()));
    }

    /** Casa de alguem: nao quebra nada e avisa que nao achou caminho. */
    @GameTest(template = BOX, timeoutTicks = 800)
    public static void corpoNaoQuebraConstrucao(GameTestHelper h) {
        BlockPos at = new BlockPos(3, 3, 3);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1))) h.setBlock(p, Blocks.OAK_PLANKS);
        h.setBlock(at, Blocks.AIR);
        h.setBlock(at.above(), Blocks.AIR);
        AiAndroidEntity b = body(h, at, null, 4);
        MineJob j = job(h, b, MineJob.Ore.DIAMOND, 1);
        h.succeedWhen(() -> {
            h.assertTrue(b.job() == null && j.end().equals("blocked"), "fim " + j.end());
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1)))
                if (!p.equals(at) && !p.equals(at.above())) h.assertBlockPresent(Blocks.OAK_PLANKS, p);
        });
    }

    /** O trabalho continua depois de salvar e abrir o mundo. */
    @GameTest(template = BOX)
    public static void trabalhoSobreviveAoSalvar(GameTestHelper h) {
        AiAndroidEntity b = cave(h, 2);
        job(h, b, MineJob.Ore.IRON, 7);
        CompoundTag t = new CompoundTag();
        b.addAdditionalSaveData(t);
        AiAndroidEntity c = ModEntities.AI_ANDROID.get().create(h.getLevel());
        c.readAdditionalSaveData(t);
        h.assertTrue(c.job() != null && c.job().ore == MineJob.Ore.IRON && c.job().wanted == 7, "perdeu o trabalho");
        h.succeed();
    }

    /** Entrar e sair: skin, chip, nivel, carga e mochila sao do corpo; nada some nem duplica. */
    @GameTest(template = BOX)
    public static void menteEntraNoCorpoDaIa(GameTestHelper h) {
        BlockPos st = new BlockPos(5, 2, 5);
        h.setBlock(st, ModBlocks.ADVANCED_SURGERY_STATION.get());
        var be = (AdvancedSurgeryStationBlockEntity) h.getBlockEntity(st);
        ServerPlayer p = PoderesTests.player(h, st.north(2));
        AiAndroidEntity b = body(h, st.south(2), p, 3);
        b.applySkin(0xFF112233, 0xFF223344, 0xFF334455, 0xFF445566, 2);
        b.setXp(500);
        b.setEnergy(42_000);
        b.addToBackpack(new ItemStack(Items.DIAMOND, 5));
        h.assertTrue(be.bodyNear(p) == b, "a maca nao viu o corpo");
        QuedasTests.online(h).put(p.getUUID(), p);
        try {
            h.assertTrue(be.startTransfer(p.getUUID(), b), "nao comecou");
            for (int k = 0; k < AdvancedSurgeryStationBlockEntity.TRANSFER_DURATION; k++) PoderesTests.tick(h, be);
        } finally {
            QuedasTests.online(h).remove(p.getUUID());
        }
        h.assertTrue(PlayerBodyState.isSynthetic(p) && !b.isAlive(), "deveria estar dentro do corpo, e ele fora do mundo");
        h.assertTrue(PlayerBodyState.getSkin(p).body() == 0xFF112233 && PlayerBodyState.getSkin(p).style() == 2 && RobotBody.battery(p) == 42_000, "skin ou carga nao vieram");
        AndroidMenu bag = AndroidMenu.ofBody(1, p.getInventory());
        h.assertTrue(bag.getSlot(0).getItem().getCount() == 5, "a mochila nao veio");
        bag.getSlot(0).set(new ItemStack(Items.DIAMOND, 3));                              // tirou 2
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CHIP_ENGINEER.get()));
        ((PersonalityChipItem) ModItems.CHIP_ENGINEER.get()).use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(BodyUnit.chip(p) == AiPersonality.ENGINEER && p.getMainHandItem().isEmpty(), "o chip nao encaixou no corpo em uso");
        AiAndroidEntity out = BodyUnit.leave(p, p.position(), 0);
        h.assertTrue(!PlayerBodyState.isSynthetic(p) && !bag.stillValid(p), "a mochila continuou aberta depois de sair");
        h.assertTrue(out.aiName().equals("Aurora") && out.aiVersion() == 3 && out.xp() == 500 && out.energy() == 42_000 && out.skinStyle() == 2
                && out.personality() == AiPersonality.ENGINEER && count(out, Items.DIAMOND) == 3, "o corpo que saiu nao e o mesmo");
        h.succeed();
    }

    /** A IA assume com o jogador dentro, trabalha, e o controle volta com tudo no lugar. */
    @GameTest(template = BOX)
    public static void iaAssumeEDevolve(GameTestHelper h) {
        ServerPlayer p = PoderesTests.player(h, new BlockPos(4, 2, 4));
        h.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);
        PlayerBodyState.enterBody(p, null);
        RobotBody.setBattery(p, 80_000);
        p.getInventory().add(new ItemStack(Items.TORCH, 9));
        AiAndroidEntity b = BodyPilot.start(p);
        h.assertTrue(b != null && BodyPilot.active(p) && p.isSpectator() && b.energy() == 80_000, "a IA nao assumiu");
        h.assertTrue(BodyPilot.start(p) == b, "assumiu duas vezes");
        b.addToBackpack(new ItemStack(Items.DIAMOND, 4));
        b.setEnergy(70_000);
        b.setHealth(20);
        BlockPos far = h.absolutePos(new BlockPos(9, 2, 9));
        b.teleportTo(far.getX() + .5, far.getY(), far.getZ() + .5);
        BodyPilot.stop(p, null);
        h.assertTrue(!BodyPilot.active(p) && !p.isSpectator() && !b.isAlive() && PlayerBodyState.isSynthetic(p), "o controle nao voltou");
        h.assertTrue(p.blockPosition().equals(far) && RobotBody.battery(p) == 70_000 && p.getHealth() <= 11, "posicao, carga ou vida erradas: " + p.getHealth());
        h.assertTrue(p.getInventory().countItem(Items.DIAMOND) == 4 && p.getInventory().countItem(Items.TORCH) == 9, "itens errados");
        h.assertTrue(count(BodyUnit.leave(p, p.position(), 0), Items.DIAMOND) == 0, "diamantes duplicados");
        h.succeed();
    }

    /** Entende ordens de varios jeitos, em portugues e ingles, e nao confunde pergunta com ordem. */
    @GameTest(template = BOX)
    public static void corpoEntendeOrdens(GameTestHelper h) {
        Object[][] yes = {{"minere diamantes", MineJob.Ore.DIAMOND, 8}, {"minera 20 ferros pra mim", MineJob.Ore.IRON, 20}, {"vai cavar ate achar diamante", MineJob.Ore.DIAMOND, 8}, {"pega 5 dima", MineJob.Ore.DIAMOND, 5},
                {"IA, procura titânio!", MineJob.Ore.TITANIUM, 16}, {"busca carvão", MineJob.Ore.COAL, 32}, {"mine 10 diamonds", MineJob.Ore.DIAMOND, 10}, {"get me some redstone", MineJob.Ore.REDSTONE, 32}, {"traz ouro", MineJob.Ore.GOLD, 16}};
        for (Object[] y : yes) {
            var o = BodyOrders.parse((String) y[0]);
            h.assertTrue(o != null && o.ore() == y[1] && o.amount() == (int) y[2], "'" + y[0] + "' virou " + o);
        }
        for (String s : new String[]{"pare", "para tudo", "volta", "pode parar de minerar", "stop", "cancela"}) {
            var o = BodyOrders.parse(s.replace("pode ", ""));
            h.assertTrue(o != null && o.mode() == -2, "'" + s + "' nao parou");
        }
        h.assertTrue(BodyOrders.parse("corta madeira").mode() == AiAndroidEntity.MODE_LUMBER && BodyOrders.parse("fica de guarda").mode() == AiAndroidEntity.MODE_SENTINEL, "madeira ou guarda");
        for (String s : new String[]{"como minero diamante?", "onde acho titanio", "qual a receita do bloco de ferro", "quanto diamante preciso", "nao minere diamante", "para que serve o cobre", "liga o reator", "minha mina de diamante", "status", "para a turbina", "desliga tudo"})
            h.assertTrue(BodyOrders.parse(s) == null, "'" + s + "' virou ordem");
        h.succeed();
    }
}

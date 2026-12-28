package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiAssistant;
import com.modtek.ai.AiRuleEngine;
import com.modtek.ai.AiSiteDesign;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import com.modtek.datacenter.os.OsState;
import com.modtek.robotics.NeuralDriveItem;
import com.modtek.surgery.CryoChamberBlockEntity;
import com.modtek.surgery.PlayerBodyState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Defeitos da Fase 1 de qualidade. Usa so a API antiga: no codigo de antes, cada teste daqui falha. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DefeitosTests {
    private static final String BOX = "caixa_teste";

    private DefeitosTests() {}

    public static OsState state(int version, List<OsState.Plant> plants) {
        return new OsState(0, "TestNet", version, 1, 1, 128, 128, 1000, 100, 2, 2, 35f, 1000, 0, true, false, 50000,
                plants, List.of(), new int[7], true, 100, AiSiteDesign.defaultFor("TestNet"), List.of(),
                new int[0], List.of(), "", true, 1000, 0, 0, 0, 0, List.of(), List.of());
    }

    @GameTest(template = BOX)
    public static void transferenciaDevolveArmadura(GameTestHelper h) {
        Player p = h.makeMockPlayer();
        ItemStack mine = new ItemStack(Items.DIAMOND_CHESTPLATE);
        mine.setDamageValue(7);
        p.setItemSlot(EquipmentSlot.CHEST, mine);
        PlayerBodyState.enterBody(p, null);
        for (EquipmentSlot s : EquipmentSlot.values()) if (s.isArmor()) h.assertTrue(p.getItemBySlot(s).isEmpty(), "o corpo robotico nao veste armadura: " + p.getItemBySlot(s));
        h.assertTrue(com.modtek.sovereign.item.SovereignArmorItem.canArmorFly(p), "sem armadura, o corpo perdeu o voo");
        ItemStack iron = new ItemStack(Items.IRON_CHESTPLATE);
        p.setItemSlot(EquipmentSlot.CHEST, iron);                                      // o robo pode vestir o que quiser por cima
        PlayerBodyState.exitBody(p);
        ItemStack back = p.getItemBySlot(EquipmentSlot.CHEST);
        h.assertTrue(back.is(Items.DIAMOND_CHESTPLATE) && back.getDamageValue() == 7, "a armadura do jogador nao voltou: " + back);
        h.assertTrue(p.getInventory().countItem(Items.IRON_CHESTPLATE) == 1, "a armadura que o robo vestia sumiu");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void corpoNaoDuplicaArmadura(GameTestHelper h) {
        Player p = h.makeMockPlayer();
        PlayerBodyState.enterBody(p, null);
        ItemStack part = com.modtek.surgery.BodyArmor.part(p, EquipmentSlot.CHEST).copy();
        h.assertTrue(EnchantmentHelper.hasBindingCurse(part) && EnchantmentHelper.hasVanishingCurse(part), "a peca deveria ser presa e sumir na morte");
        com.modtek.sovereign.energy.MetalReserve.set(part, 321);                        // mundo antigo: a peca estava vestida
        p.setItemSlot(EquipmentSlot.CHEST, part.copy());
        com.modtek.surgery.BodyArmor.ensure(p);
        h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && com.modtek.sovereign.energy.MetalReserve.get(com.modtek.surgery.BodyArmor.part(p, EquipmentSlot.CHEST)) == 321, "a peca antiga nao virou parte do corpo");
        p.getInventory().setItem(9, part);
        PlayerBodyState.exitBody(p);
        p.getInventory().tick();
        h.assertTrue(p.getInventory().getItem(9).isEmpty(), "sobrou uma copia da armadura no inventario");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void iaEntendeParaENao(GameTestHelper h) {
        OsState st = state(4, List.of());
        for (String s : new String[]{"mostra a energia de todas as usinas para mim", "não desliga tudo", "nunca desligue todas as usinas", "por que a turbina não liga tudo?"}) {
            var e = AiAssistant.answer(s, 4, st).effect();
            h.assertTrue(e == AiAssistant.Effect.NONE, "'" + s + "' virou " + e);
        }
        h.assertTrue(AiAssistant.answerAll("deixar recado oi pessoal e liga tudo", 4, st).size() == 1, "o recado virou ordem");
        h.assertTrue(AiAssistant.answer("desligue tudo", 4, st).effect() == AiAssistant.Effect.STOP_ALL, "desligue tudo");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void regraEntendeAcaoCerta(GameTestHelper h) {
        var on = AiRuleEngine.parse("quando anoitecer liga todas as usinas para mim");
        h.assertTrue(on != null && on.action == AiRuleEngine.Action.START_ALL, "'para mim' virou desligar");
        var off = AiRuleEngine.parse("quando amanhecer desativa todas as usinas");
        h.assertTrue(off != null && off.action == AiRuleEngine.Action.STOP_ALL, "'desativa' virou ligar");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void androideMortoSoltaIaEMochila(GameTestHelper h) {
        var bot = h.spawn(ModEntities.AI_ANDROID.get(), new BlockPos(3, 2, 3));
        bot.applyIdentity("Athena", 3, com.modtek.ai.AiPersonality.SENTINEL, -1, -1, null);
        bot.addToBackpack(new ItemStack(Items.DIAMOND, 5));
        bot.kill();
        List<ItemStack> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(3, 2, 3))).inflate(3)).stream().map(ItemEntity::getItem).toList();
        h.assertTrue(drops.stream().anyMatch(s -> s.is(Items.DIAMOND) && s.getCount() == 5), "mochila perdida");
        h.assertTrue(drops.stream().anyMatch(s -> NeuralDriveItem.hasAi(s) && NeuralDriveItem.aiName(s).equals("Athena") && NeuralDriveItem.aiVersion(s) == 3), "IA perdida");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void enderecoDeSiteNaoRepete(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 2, 1), b = new BlockPos(5, 2, 5);
        String[] dom = new String[2];
        int i = 0;
        for (BlockPos q : new BlockPos[]{a, b}) {
            h.setBlock(q, ModBlocks.AI_TERMINAL.get());
            var t = (AiTerminalBlockEntity) h.getBlockEntity(q);
            t.setSite(AiSiteDesign.defaultFor("igual"));
            t.pressButton(2, h.makeMockPlayer());
            dom[i++] = t.site().domain();
        }
        h.assertTrue(dom[0].equals("igual.tek") && !dom[1].equals(dom[0]), "dominios: " + dom[0] + " e " + dom[1]);
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void terminalQuebradoEsqueceSenha(GameTestHelper h) {
        BlockPos q = new BlockPos(2, 2, 2);
        h.setBlock(q, ModBlocks.AI_TERMINAL.get());
        var net = ModNetworkSavedData.get(h.getLevel().getServer());
        String dim = h.getLevel().dimension().location().toString();
        long pos = h.absolutePos(q).asLong();
        net.setOwner(dim, pos, UUID.randomUUID());
        net.setPassword(dim, pos, "abc123");
        h.setBlock(q, Blocks.AIR);
        h.assertTrue(!net.isProtected(dim, pos) && net.owner(dim, pos) == null, "senha e dono ficaram para o proximo Terminal");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void driveNaoCopiaIaSemTreino(GameTestHelper h) {
        BlockPos q = new BlockPos(2, 2, 2);
        h.setBlock(q, ModBlocks.AI_TERMINAL.get());
        Player p = h.makeMockPlayer();
        ItemStack drive = new ItemStack(ModItems.NEURAL_DRIVE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, drive);
        drive.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit(h, q)));
        h.assertTrue(!NeuralDriveItem.hasAi(drive), "copiou uma IA que nao existe");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void voltarComCarneLiberaCamara(GameTestHelper h) {
        BlockPos st = new BlockPos(2, 2, 2), cr = new BlockPos(5, 2, 2);
        h.setBlock(st, ModBlocks.ADVANCED_SURGERY_STATION.get());
        h.setBlock(cr, ModBlocks.CRYO_CHAMBER.get());
        Player p = h.makeMockPlayer();
        PlayerBodyState.enterBody(p, null);
        var chamber = (CryoChamberBlockEntity) h.getBlockEntity(cr);
        chamber.storeBody(p.getUUID(), "Teste");
        PlayerBodyState.preserveOriginalBody(p, h.getLevel().dimension().location().toString(), h.absolutePos(cr).asLong());
        p.setShiftKeyDown(true);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SYNTHETIC_FLESH_BODY.get()));
        h.getBlockState(st).use(h.getLevel(), p, InteractionHand.MAIN_HAND, hit(h, st));
        h.assertTrue(!PlayerBodyState.isSynthetic(p) && !chamber.hasBody(), "a camara ficou ocupada por quem ja voltou");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void camaraDestruidaLongeDoDono(GameTestHelper h) {
        BlockPos st = new BlockPos(2, 2, 2), cr = new BlockPos(5, 2, 2);
        h.setBlock(st, ModBlocks.ADVANCED_SURGERY_STATION.get());
        Player p = h.makeMockPlayer();
        PlayerBodyState.enterBody(p, null);
        PlayerBodyState.preserveOriginalBody(p, h.getLevel().dimension().location().toString(), h.absolutePos(cr).asLong());
        p.setShiftKeyDown(true);
        h.getBlockState(st).use(h.getLevel(), p, InteractionHand.MAIN_HAND, hit(h, st));
        h.assertTrue(PlayerBodyState.isSynthetic(p) && PlayerBodyState.isOriginalLost(p), "voltou a um corpo que nao existe mais");
        h.succeed();
    }

    static BlockHitResult hit(GameTestHelper h, BlockPos rel) {
        BlockPos q = h.absolutePos(rel);
        return new BlockHitResult(Vec3.atCenterOf(q), Direction.UP, q, false);
    }
}

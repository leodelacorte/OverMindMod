package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.core.link.BlockLinks;
import com.modtek.core.link.BlockLinks.Kind;
import com.modtek.core.link.BlockLinks.Link;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.AndroidSkinStationBlockEntity;
import com.modtek.robotics.MetalRepair;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.sovereign.registry.ModItems;
import com.modtek.surgery.BodyArmor;
import com.modtek.surgery.PlayerBodyState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Cabos que aparecem sozinhos entre blocos, e o reparo com metal na Estacao de Skin. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LigacoesTests {
    private static final String BOX = "caixa_teste";

    private LigacoesTests() {}

    private static List<Link> links(GameTestHelper h, BlockPos at) {
        List<Link> out = new ArrayList<>();
        BlockLinks.of(h.getLevel(), h.getBlockEntity(at), out::add);
        return out;
    }

    private static void put(GameTestHelper h, BlockPos at, Block b, Direction f) {
        h.setBlock(at, b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, f));
    }

    /** Todo cabo comeca num bloco, termina no outro e nao da um pulo no meio. */
    private static void check(GameTestHelper h, Link l, String what) {
        Vec3 a = l.path().get(0), b = l.path().get(l.path().size() - 1);
        h.assertTrue(new AABB(l.a()).inflate(.12).contains(a) && new AABB(l.b()).inflate(.12).contains(b), what + ": ponta fora do bloco " + a + " " + b);
        for (int i = 1; i < l.path().size(); i++) {
            double d = l.path().get(i).distanceTo(l.path().get(i - 1));
            h.assertTrue(Double.isFinite(d) && d < 1.2, what + ": pulo de " + d);
        }
    }

    @GameTest(template = BOX)
    public static void tecladoEMouseSeLigamAoMonitor(GameTestHelper h) {
        BlockPos m = new BlockPos(8, 3, 8);
        for (Direction f : Direction.Plane.HORIZONTAL) {
            put(h, m, ModBlocks.PC_MONITOR.get(), f);
            h.assertTrue(links(h, m).isEmpty(), "cabo sem teclado");
            for (BlockPos k : new BlockPos[]{m.relative(f), m.relative(f.getClockWise()), m.relative(f.getOpposite()).below(), m.relative(f, 2).above()}) {
                put(h, k, ModBlocks.KEYBOARD_AND_MOUSE.get(), f);
                List<Link> l = links(h, m);
                h.assertTrue(l.size() == 2 && l.stream().allMatch(x -> x.kind() == Kind.USB), "esperava 2 fios, veio " + l.size());
                l.forEach(x -> check(h, x, "teclado " + f));
                h.setBlock(k, Blocks.AIR);
            }
            put(h, m.relative(f, 3), ModBlocks.KEYBOARD_AND_MOUSE.get(), f);
            h.assertTrue(links(h, m).isEmpty(), "ligou longe demais");
            h.setBlock(m.relative(f, 3), Blocks.AIR);
        }
        // dois monitores: o teclado fica so com o mais perto
        put(h, m.east(2), ModBlocks.PC_MONITOR.get(), Direction.NORTH);
        put(h, m, ModBlocks.PC_MONITOR.get(), Direction.NORTH);
        put(h, m.north(), ModBlocks.KEYBOARD_AND_MOUSE.get(), Direction.NORTH);
        h.assertTrue(links(h, m).size() == 2 && links(h, m.east(2)).isEmpty(), "o teclado se ligou a dois monitores");
        put(h, m.west(), ModBlocks.PC_CASE_STANDARD.get(), Direction.NORTH);
        List<Link> all = links(h, m);
        h.assertTrue(all.size() == 3 && all.get(2).kind() == Kind.VIDEO, "o gabinete nao se ligou");
        check(h, all.get(2), "gabinete");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void maquinasVizinhasGanhamCabo(GameTestHelper h) {
        BlockPos a = new BlockPos(6, 3, 8);
        put(h, a, ModBlocks.DATACENTER_RACK.get(), Direction.NORTH);
        put(h, a.east(), ModBlocks.DATACENTER_RACK.get(), Direction.NORTH);
        List<Link> l = links(h, a);
        h.assertTrue(l.size() == 1 && l.get(0).kind() == Kind.NET && links(h, a.east()).isEmpty(), "o par de racks tem que ter 1 cabo, saindo de um lado so");
        check(h, l.get(0), "racks");
        put(h, a.above(), ModBlocks.DATACENTER_RACK.get(), Direction.NORTH);
        links(h, a).forEach(x -> check(h, x, "empilhado"));
        h.assertTrue(links(h, a).size() == 2, "empilhado: " + links(h, a).size());
        put(h, a.east(), ModBlocks.RACK_COOLER.get(), Direction.NORTH);
        h.setBlock(a.above(), Blocks.AIR);
        l = links(h, a);
        h.assertTrue(l.size() == 2 && l.stream().allMatch(x -> x.kind() == Kind.COLD), "o resfriador tem ida e volta");
        h.setBlock(a.east(), ModBlocks.DATACENTER_UPS.get());
        l = links(h, a);
        h.assertTrue(l.size() == 2 && l.stream().anyMatch(x -> x.kind() == Kind.POWER), "o nobreak manda energia e dados");
        h.setBlock(a.east(), Blocks.STONE);
        h.assertTrue(links(h, a).isEmpty(), "cabo para uma pedra");
        // cubo de energia: so pela face de saida
        put(h, a, ModBlocks.ENERGY_CUBE_T1.get(), Direction.EAST);
        put(h, a.east(), ModBlocks.DATACENTER_RACK.get(), Direction.NORTH);
        h.assertTrue(links(h, a).size() == 1 && links(h, a).get(0).kind() == Kind.POWER, "cubo sem cabo");
        put(h, a, ModBlocks.ENERGY_CUBE_T1.get(), Direction.WEST);
        h.assertTrue(links(h, a).isEmpty(), "cubo com cabo na face errada");
        h.succeed();
    }

    private static AndroidSkinStationBlockEntity booth(GameTestHelper h, BlockPos master) {
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(3, 1, 3), new BlockPos(14, 1, 14))) h.setBlock(q, Blocks.STONE);
        var s = ModBlocks.ANDROID_SKIN_STATION.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
        h.assertTrue(ModBlocks.ANDROID_SKIN_STATION.get().fill(h.getLevel(), s, h.absolutePos(master)), "sem espaco");
        return (AndroidSkinStationBlockEntity) h.getBlockEntity(master);
    }

    private static void wear(ServerPlayer p, ForgedMetal m) {
        ItemStack[] set = {new ItemStack(ModItems.SOVEREIGN_HOOD.get()), new ItemStack(ModItems.SOVEREIGN_CHESTPLATE.get()), new ItemStack(ModItems.SOVEREIGN_LEGGINGS.get()), new ItemStack(ModItems.SOVEREIGN_BOOTS.get())};
        EquipmentSlot[] at = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            m.apply(set[i]);
            set[i].setDamageValue(60);
            p.setItemSlot(at[i], set[i]);
        }
        MetalReserve.set(set[1], 300);
        set[0].getOrCreateTag().putLong(SovereignDamage.TAG_DAMAGED_UNTIL, p.level().getGameTime() + 500);
    }

    @GameTest(template = BOX, timeoutTicks = 200)
    public static void cabineConsertaArmaduraComMetal(GameTestHelper h) {
        var be = booth(h, new BlockPos(8, 2, 8));
        ServerPlayer p = PoderesTests.player(h, new BlockPos(8, 2, 4));
        h.assertTrue(be.startRepair(p).equals("repair_none"), "reparo sem armadura");
        wear(p, ForgedMetal.GOLD);
        h.assertTrue(be.startRepair(p).equals("metal_empty"), "reparo sem metal");
        ItemStack iron = new ItemStack(Items.IRON_INGOT, 2), gold = new ItemStack(Items.GOLD_BLOCK, 3);
        h.assertTrue(be.insert(p, iron).equals("metal_in") && iron.getCount() == 1 && be.units() == 100, "lingote nao entrou");
        h.assertTrue(be.insert(p, gold).equals("metal_other") && gold.getCount() == 3, "misturou metais");
        h.assertTrue(be.startRepair(p).equals("metal_wrong"), "aceitou o metal errado");
        ItemStack back = be.drain();
        h.assertTrue(back.is(Items.IRON_INGOT) && back.getCount() == 1 && be.units() == 0, "nao devolveu o ferro");
        h.assertTrue(be.insert(p, new ItemStack(Items.DIAMOND)).equals("metal_bad"), "aceitou diamante");
        p.getInventory().setItem(3, gold);
        h.assertTrue(be.melt(p, Items.IRON_INGOT, 1).equals("metal_missing") && be.melt(p, Items.GOLD_BLOCK, 2).equals("metal_in") && gold.getCount() == 1, "a tela nao derreteu 2 blocos");
        float before = be.units(), need = MetalRepair.need(p);
        h.assertTrue(before == 1800 && need > 700, "conta: " + before + " " + need);
        h.assertTrue(be.startRepair(p).equals("repair_start") && be.startRepair(p).equals("repair_busy"), "nao comecou");
        h.runAfterDelay(AndroidSkinStationBlockEntity.REPAIR_TICKS + 10, () -> {
            for (ItemStack s : p.getArmorSlots()) h.assertTrue(!s.isDamaged() && !SovereignDamage.isDamaged(s, h.getLevel()), "peca ainda estragada: " + s + " " + s.getDamageValue());
            h.assertTrue(MetalReserve.get(p.getItemBySlot(EquipmentSlot.CHEST)) > 990, "reserva: " + MetalReserve.get(p.getItemBySlot(EquipmentSlot.CHEST)));
            float spent = before - be.units();
            h.assertTrue(spent > need * .7f && spent < need * 1.1f, "gastou " + spent + " de " + need);
            var copy = new AndroidSkinStationBlockEntity(be.getBlockPos(), be.getBlockState());
            copy.load(be.saveWithoutMetadata());
            h.assertTrue(copy.units() == be.units() && copy.metal() == ForgedMetal.GOLD, "o tanque nao ficou salvo");
            int ingots = (int) (be.units() / 100);
            h.getLevel().destroyBlock(be.getBlockPos().above(2), false);                                  // quebra por uma casa qualquer
            int dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(be.getBlockPos()).inflate(4), e -> e.getItem().is(Items.GOLD_INGOT)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(dropped == ingots, "caiu " + dropped + " de " + ingots);
            h.succeed();
        });
    }

    @GameTest(template = BOX, timeoutTicks = 200)
    public static void cabineConsertaOCorpoRobotico(GameTestHelper h) {
        var be = booth(h, new BlockPos(8, 2, 8));
        ServerPlayer p = PoderesTests.player(h, new BlockPos(8, 2, 4));
        PlayerBodyState.enterBody(p, null);
        ItemStack chest = BodyArmor.part(p, EquipmentSlot.CHEST);
        MetalReserve.set(chest, 900);
        p.setHealth(4);
        for (int i = 0; i < 2; i++) be.insert(p, new ItemStack(MetalRepair.wants(p).ingot().getItem()));
        h.assertTrue(be.units() > 0 && be.startRepair(p).equals("repair_start"), "nao comecou no corpo");
        h.runAfterDelay(AndroidSkinStationBlockEntity.REPAIR_TICKS + 10, () -> {
            h.assertTrue(p.getHealth() > p.getMaxHealth() - .5f, "vida " + p.getHealth());
            h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "vestiu armadura no corpo");
            // corpo da IA parado na cabine
            AiAndroidEntity b = ModEntities.AI_ANDROID.get().create(h.getLevel());
            b.applyIdentity("Aurora", 1, com.modtek.ai.AiPersonality.ANALYST, -1, -1, p.getUUID());
            b.setPos(be.stand());
            h.getLevel().addFreshEntity(b);
            be.dock(b);
            String full = be.startRepair(p);
            h.assertTrue(full.equals("repair_occupied"), "corpo inteiro: " + full);
            for (int i = 0; i < 3; i++) be.insert(p, be.units() < 1 ? new ItemStack(Items.IRON_INGOT) : be.metal().ingot());
            b.setHealth(b.getMaxHealth() - 6);
            h.assertTrue(be.startRepair(p).equals("repair_start"), "nao consertou o corpo da IA");
            be.cancelRepair();
            h.assertTrue(be.repairProgress(0) == 0, "nao parou");
            b.discard();
            h.succeed();
        });
    }
}

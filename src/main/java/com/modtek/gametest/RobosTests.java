package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import com.modtek.robotics.WorkerRobotEntity;
import com.modtek.robotics.WorkerRobots;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Robos Trabalhadores: aula por cliques, rota, recolhedor, reposicao, ordens faladas e nada de item perdido ou dobrado. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RobosTests {
    private static final String BOX = "caixa_teste";
    private static final BlockPos A = new BlockPos(1, 2, 1), B = new BlockPos(5, 2, 5), MID = new BlockPos(3, 2, 3);

    private RobosTests() {}

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "chefe"));
        var v = h.absolutePos(MID).getCenter();
        p.moveTo(v.x, v.y, v.z, 0, 0);
        return p;
    }

    /** Robo com a versao da IA escolhida e a fabrica do tamanho da caixa de teste. */
    private static WorkerRobotEntity robot(GameTestHelper h, ServerPlayer p, int version) {
        var w = new WorkerRobotEntity(ModEntities.WORKER_ROBOT.get(), h.getLevel()) {
            @Override protected int orders(@Nullable AiTerminalBlockEntity t) { return version; }
            @Override protected int factory() { return 4; }
        };
        var v = h.absolutePos(MID);
        w.moveTo(v.getX() + .5, v.getY(), v.getZ() + .5, 0, 0);
        w.bind(p.getUUID(), v);
        h.getLevel().addFreshEntity(w);
        return w;
    }

    private static Container box(GameTestHelper h, BlockPos at, net.minecraft.world.level.block.Block b) {
        h.setBlock(at, b);
        return (Container) h.getBlockEntity(at);
    }

    private static int count(Container c, Item i) { return c.countItem(i); }

    private static int total(WorkerRobotEntity w, Item i, Container... cs) {
        int n = w.carried().is(i) ? w.carried().getCount() : 0;
        for (Container c : cs) n += count(c, i);
        return n;
    }

    @GameTest(template = BOX, timeoutTicks = 700)
    public static void roboLevaTudo(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container a = box(h, A, Blocks.CHEST), b = box(h, B, Blocks.BARREL);
        a.setItem(0, new ItemStack(Items.IRON_INGOT, 40));
        a.setItem(5, new ItemStack(Items.DIAMOND, 3));
        WorkerRobotEntity w = robot(h, p, 1);
        w.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(WorkerRobots.show(p, h.absolutePos(A)) && WorkerRobots.show(p, h.absolutePos(B)), "a aula nao pegou");
        h.assertTrue(!WorkerRobots.show(p, h.absolutePos(A)), "a aula nao terminou");
        h.onEachTick(() -> h.assertTrue(total(w, Items.IRON_INGOT, a, b) == 40 && total(w, Items.DIAMOND, a, b) == 3, "item sumiu ou dobrou"));
        h.succeedWhen(() -> {
            h.assertTrue(count(b, Items.IRON_INGOT) == 40 && count(b, Items.DIAMOND) == 3, "faltou levar: " + w.status() + " " + count(b, Items.IRON_INGOT));
            w.discard();
        });
    }

    /** Recolhedor v3: guarda o que o forno assou e repoe o minerio que acabou; nao mistura nem inventa receita. */
    @GameTest(template = BOX, timeoutTicks = 700)
    public static void recolhedorCuidaDoForno(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container chest = box(h, A, Blocks.CHEST), oven = box(h, B, Blocks.FURNACE), idle = box(h, new BlockPos(5, 2, 1), Blocks.FURNACE);
        chest.setItem(0, new ItemStack(Items.RAW_IRON, 64));
        oven.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        oven.setItem(2, new ItemStack(Items.IRON_INGOT, 10));
        WorkerRobotEntity w = robot(h, p, 3);
        w.interact(p, InteractionHand.MAIN_HAND);
        WorkerRobots.show(p, h.absolutePos(A));
        w.interact(p, InteractionHand.MAIN_HAND);
        h.succeedWhen(() -> {
            h.assertTrue(count(chest, Items.IRON_INGOT) == 10, "nao guardou: " + w.status());
            h.assertTrue(oven.getItem(0).getCount() == 32, "nao repos: " + oven.getItem(0));
            h.assertTrue(idle.isEmpty() && total(w, Items.RAW_IRON, chest, oven) == 66, "mexeu no forno vazio ou perdeu minerio");
            w.discard();
        });
    }

    /** Fornalha comum: carvao vai para o fogo, pedra que nao assa fica no bau. */
    @GameTest(template = BOX, timeoutTicks = 500)
    public static void fornalhaRecebeCerto(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container a = box(h, A, Blocks.CHEST), oven = box(h, B, Blocks.FURNACE);
        a.setItem(0, new ItemStack(Items.DIRT, 5));
        a.setItem(1, new ItemStack(Items.COAL, 5));
        a.setItem(2, new ItemStack(Items.RAW_GOLD, 5));
        WorkerRobotEntity w = robot(h, p, 2);
        w.teach(h.absolutePos(A), h.absolutePos(B));
        h.succeedWhen(() -> {
            h.assertTrue(count(a, Items.COAL) == 0 && count(a, Items.RAW_GOLD) == 0, "nao abasteceu");
            h.assertTrue(count(a, Items.DIRT) == 5 && (oven.getItem(0).is(Items.RAW_GOLD) || oven.getItem(2).is(Items.GOLD_INGOT)), "pos errado: " + oven.getItem(0) + oven.getItem(1));
            w.discard();
        });
    }

    /** Sem IA dorme; guardado com a chave devolve a carga e lembra a rota; estranho nao manda. */
    @GameTest(template = BOX, timeoutTicks = 200)
    public static void roboDormeEGuarda(GameTestHelper h) {
        ServerPlayer p = player(h);
        Container a = box(h, A, Blocks.CHEST);
        box(h, B, Blocks.CHEST);
        a.setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        WorkerRobotEntity w = robot(h, p, 0);
        w.teach(h.absolutePos(A), h.absolutePos(B));
        ServerPlayer thief = player(h);
        w.interact(thief, InteractionHand.MAIN_HAND);
        h.assertTrue(!WorkerRobots.show(thief, h.absolutePos(A)), "estranho ensinou o robo");
        h.runAfterDelay(60, () -> {
            h.assertTrue(w.asleep() && count(a, Items.IRON_INGOT) == 5, "trabalhou sem IA");
            var tag = w.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            tag.put("Carry", new ItemStack(Items.EMERALD, 7).save(new net.minecraft.nbt.CompoundTag()));
            w.load(tag);
            w.hurt(h.getLevel().damageSources().generic(), 1000);
            var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(MID)).inflate(5)).stream().map(ItemEntity::getItem).toList();
            h.assertTrue(drops.stream().anyMatch(s -> s.is(Items.EMERALD) && s.getCount() == 7), "perdeu a carga: " + drops);
            h.assertTrue(drops.stream().filter(s -> s.is(ModItems.WORKER_ROBOT.get())).count() == 1
                    && drops.stream().anyMatch(s -> s.is(ModItems.WORKER_ROBOT.get()) && s.getTag().getCompound("Route").contains("From")), "perdeu o robo ou a rota: " + drops);
            h.succeed();
        });
    }

    /** Com Terminal de verdade: a IA liga o robo, obedece a frase nas duas linguas e deixa as outras frases em paz. */
    @GameTest(template = BOX, timeoutTicks = 200)
    public static void iaMandaNosRobos(GameTestHelper h) {
        h.setBlock(A, ModBlocks.AI_TERMINAL.get());
        BlockPos term = h.absolutePos(A);
        DiversaoTests.siteBase(h.getLevel(), term);
        var t = (AiTerminalBlockEntity) h.getBlockEntity(A);
        var n = t.saveWithoutMetadata();
        n.putInt("Trained", 1);
        t.load(n);
        ServerPlayer p = player(h);
        t.pressButton(0, p);
        WorkerRobotEntity w = ModEntities.WORKER_ROBOT.get().create(h.getLevel());
        BlockPos at = h.absolutePos(B);
        w.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        w.bind(p.getUUID(), term);
        h.getLevel().addFreshEntity(w);
        h.runAfterDelay(80, () -> {
            List<Component> said = new ArrayList<>();
            h.assertTrue(t.isOnline() && w.status() == WorkerRobotEntity.Status.LEARN, "nao acordou: " + w.status());
            h.assertTrue(WorkerRobots.hear(p, t, "robôs, parem!", said::add) && w.status() == WorkerRobotEntity.Status.PAUSED, "nao parou");
            h.assertTrue(WorkerRobots.hear(p, t, "robots, back to work", said::add) && !w.asleep(), "nao voltou");
            h.assertTrue(WorkerRobots.hear(p, t, "o que os robôs estão fazendo?", said::add) && said.size() == 4, "nao contou: " + said.size());
            h.assertTrue(!WorkerRobots.hear(p, t, "liga o reator", said::add) && !WorkerRobots.hear(player(h), t, "robôs, parem", said::add), "ouviu quem nao devia");
            h.assertTrue(WorkerRobotEntity.crew(1) == 2 && WorkerRobotEntity.crew(4) == 8, "tamanho da equipe");
            w.discard();
            h.succeed();
        });
    }
}

package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.MarketData;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.BodyTask;
import com.modtek.surgery.BodyPilot;
import com.modtek.surgery.BodyUnit;
import com.modtek.surgery.PlayerBodyState;
import com.modtek.surgery.Reserve;
import com.modtek.surgery.Rig;
import com.modtek.surgery.RobotBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Roteiro de dois jogadores de verdade num servidor dedicado (so com -Dmodtek.duplo=true, ./gradlew runServer -Pduplo).
 * Espera "Ana" e "Bia" entrarem (runFotos -Pservidor=... -Pnome=...), faz os casos que os GameTests nao alcancam e escreve [DUPLO].
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class DuoScript {
    private static final boolean ON = Boolean.getBoolean("modtek.duplo");

    /** Um caso: prepara, espera ate {@code ok} valer, ou falha em {@code ticks}. */
    private record Case(String name, int ticks, Runnable setup, BooleanSupplier ok) {}

    private static final List<Case> CASES = new ArrayList<>();
    private static MinecraftServer server;
    private static int index = -1, timer, passed;
    private static BlockPos spot;
    private static AiAndroidEntity spare;
    private static UUID spareId;
    private static float health;
    private static int seen;

    private DuoScript() {}

    private static ServerPlayer who(String n) { return server.getPlayerList().getPlayerByName(n); }

    private static ServerPlayer ana() { return who("Ana"); }

    private static ServerPlayer bia() { return who("Bia"); }

    private static void say(String s) { ModTek.LOGGER.info("[DUPLO] {}", s); }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        server = e.getServer();
        if (index < 0) {
            if (ana() == null || bia() == null || ++timer < 100) return;
            plan();
            index = 0;
            timer = 0;
        }
        if (index >= CASES.size()) {
            if (++timer == 100) {
                say("fim: " + passed + "/" + CASES.size());
                server.halt(false);
            }
            return;
        }
        Case c = CASES.get(index);
        boolean ok = false;
        try {
            if (timer++ == 0) c.setup.run();
            else ok = timer > 3 && c.ok.getAsBoolean();
        } catch (Throwable t) {
            ModTek.LOGGER.error("[DUPLO] " + c.name, t);
            timer = c.ticks;
        }
        if (!ok && timer < c.ticks) return;
        ServerPlayer a = ana();
        say((ok ? "ok    " : "FALHOU ") + c.name + " em " + timer + " ticks" + (ok || a == null ? "" : " | ana " + a.position() + " vida=" + a.getHealth() + " mundo=" + a.level().dimension().location() + " robo=" + PlayerBodyState.isSynthetic(a)));
        if (ok) passed++;
        index++;
        timer = 0;
    }

    private static void body(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        PlayerBodyState.enterBody(p, null);
        BodyUnit.of(p).putInt("AiVersion", 4);
        Rig.set(p, Rig.NONE.withAi(4).withCore(3));
        RobotBody.setBattery(p, 1_000_000);
        PlayerBodyState.sync(p);
        p.setHealth(p.getMaxHealth());
    }

    private static void to(ServerPlayer p, BlockPos at) { p.teleportTo(p.server.overworld(), at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0); }

    private static void plan() {
        ServerLevel l = server.overworld();
        spot = new BlockPos(0, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0), 0);
        CASES.add(new Case("os dois entram no corpo robotico", 100, () -> {
            for (ServerPlayer p : List.of(ana(), bia())) body(p);
            to(ana(), spot);
            to(bia(), spot.south(3));
        }, () -> timer > 60 && PlayerBodyState.isSynthetic(ana()) && PlayerBodyState.isSynthetic(bia())));
        CASES.add(new Case("reflexo v1: sai sozinha da lava", 160, () -> {
            for (BlockPos q : BlockPos.betweenClosed(spot.offset(20, -1, -1), spot.offset(22, -1, 1))) l.setBlock(q, Blocks.LAVA.defaultBlockState(), 3);
            to(ana(), spot.offset(18, 0, 0));
            health = ana().getHealth();
        }, () -> {
            if (timer == 40) ana().teleportTo(l, spot.getX() + 20.3, spot.getY() - 1, spot.getZ() + .5, 0, 0);
            return timer > 110 && ana().isAlive() && !ana().isInLava() && ana().getHealth() > health * .5f;
        }));
        CASES.add(new Case("reflexo v2: desvia da flecha", 160, () -> {
            to(ana(), spot);
            ana().clearFire();
        }, () -> {
            if (timer == 40) {
                ana().setHealth(ana().getMaxHealth());
                health = ana().getHealth();
                Arrow a = EntityType.ARROW.create(l);
                a.setPos(spot.getX() + .5, spot.getY() + 1, spot.getZ() + 8);
                a.shoot(0, .05, -1, 2, 0);
                l.addFreshEntity(a);
            }
            return timer > 80 && ana().getHealth() >= health && Math.abs(ana().getX() - spot.getX() - .5) > .3;
        }));
        CASES.add(new Case("obra em morro torto", 900, () -> {
            BlockPos at = spot.offset(40, 0, 0);
            for (int x = -6; x <= 10; x++) for (int z = -6; z <= 10; z++) for (int y = 0; y < Math.max(0, x / 2); y++) l.setBlock(at.offset(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
            to(bia(), at.offset(-8, 0, 0));
            spare = ModEntities.AI_ANDROID.get().create(l);
            spare.moveTo(at.getX() - 5, at.getY(), at.getZ() - 5);
            spare.applyIdentity("Obra", 4, AiPersonality.ANALYST, -1, -1, bia().getUUID());
            spare.setEnergy(100_000);
            spare.setTask(new BodyTask(BodyTask.Kind.BUILD, at.above(), "farm_pedra", Direction.SOUTH, true));
            l.addFreshEntity(spare);
        }, () -> spare.task() == null && l.getBlockStates(new net.minecraft.world.phys.AABB(spot.offset(40, 2, 0)).inflate(8)).anyMatch(s -> s.is(ModBlocks.MECHANICAL_DRILL.get()))));
        CASES.add(new Case("drone entrega no jogador", 700, () -> {
            to(bia(), spot.south(3));
            MarketData.get(server).send(bia().getUUID(), new ItemStack(Items.EMERALD, 5));
        }, () -> bia().getInventory().countItem(Items.EMERALD) == 5));
        CASES.add(new Case("dois na mesma maquina nao duplicam", 60, () -> {
            BlockPos at = spot.offset(2, 0, 2);
            l.setBlock(at, ModBlocks.ITEM_DRUM.get().defaultBlockState(), 3);
            BlockPos lathe = spot.offset(-2, 0, 1);
            l.setBlock(lathe, ModBlocks.CNC_LATHE.get().defaultBlockState(), 3);
            var be = (com.modtek.machines.shaping.ShapingMachineBlockEntity) l.getBlockEntity(lathe);
            be.items().setStackInSlot(com.modtek.machines.shaping.ShapingMachineBlockEntity.OUT, new ItemStack(Items.DIAMOND, 32));
            for (ServerPlayer p : List.of(ana(), bia())) {
                to(p, spot);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                net.minecraftforge.network.NetworkHooks.openScreen(p, be, lathe);
            }
            for (ServerPlayer p : List.of(ana(), bia())) for (int i = 0; i < p.containerMenu.slots.size(); i++) if (p.containerMenu.getSlot(i).getItem().is(Items.DIAMOND)) p.containerMenu.quickMoveStack(p, i);
            seen = ana().getInventory().countItem(Items.DIAMOND) + bia().getInventory().countItem(Items.DIAMOND) + be.items().getStackInSlot(com.modtek.machines.shaping.ShapingMachineBlockEntity.OUT).getCount();
        }, () -> {
            if (timer == 30) for (ServerPlayer p : List.of(ana(), bia())) p.closeContainer();
            return timer > 40 && seen == 32;
        }));
        CASES.add(new Case("cair da rede com a IA no controle e voltar", 900, () -> {
            to(ana(), spot);
            seen = 0;
        }, () -> {
            ServerPlayer a = ana();
            if (timer == 20) seen = BodyPilot.start(a) != null ? 1 : -1;
            if (timer == 60) a.connection.disconnect(Component.literal("teste de queda"));
            if (timer > 60 && a == null) seen = 2;
            return seen == 2 && a != null && timer > 200 && !BodyPilot.active(a) && a.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && PlayerBodyState.isSynthetic(a)
                    && l.getEntitiesOfClass(AiAndroidEntity.class, a.getBoundingBox().inflate(30), b -> b.isOwner(a) && b.pilot() != null).isEmpty();
        }));
        CASES.add(new Case("reserva dorme no Nether com o lugar descarregado", 900, () -> {
            ServerLevel n = server.getLevel(Level.NETHER);
            BlockPos at = new BlockPos(3_000, 100, 3_000);
            n.getChunk(at);
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, 4, 3))) n.setBlock(q, (q.getY() == at.getY() - 1 ? Blocks.OBSIDIAN : Blocks.AIR).defaultBlockState(), 2);
            ana().teleportTo(n, at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        }, () -> {
            ServerLevel n = server.getLevel(Level.NETHER);
            if (timer == 60) {
                spare = ModEntities.AI_ANDROID.get().create(n);
                spare.moveTo(3_002.5, 100, 3_000.5);
                spare.applyIdentity("Reserva", 4, AiPersonality.ANALYST, -1, -1, ana().getUUID());
                spare.setEnergy(100_000);
                n.addFreshEntity(spare);
                spareId = spare.getUUID();
            }
            if (timer == 80) Reserve.toggle(ana());
            if (timer == 110) {
                if (!Reserve.ready(ana())) say("reserva nao ficou pronta");
                to(ana(), spot);
            }
            return timer > 700 && n.getEntity(spareId) == null && Reserve.ready(ana());
        }));
        CASES.add(new Case("morre aqui e acorda no Nether", 900, () -> {
            ana().getInventory().add(new ItemStack(Items.NETHER_STAR, 1));
            ana().getPersistentData().remove("ModTekReflex");
            ana().invulnerableTime = 0;
            RobotBody.setBattery(ana(), 100);                                          // sem carga o reflexo v4 nao segura o golpe
            ana().hurt(l.damageSources().fellOutOfWorld(), 10_000);
        }, () -> ana() != null && ana().level().dimension() == Level.NETHER && ana().isAlive() && PlayerBodyState.isSynthetic(ana()) && !Reserve.ready(ana())
                && ana().distanceToSqr(new Vec3(3_002.5, 100, 3_000.5)) < 16));
        CASES.add(new Case("a estrela ficou em um lugar so", 200, () -> to(ana(), spot), () -> {
            if (timer < 60) return false;
            int n = ana().getInventory().countItem(Items.NETHER_STAR);
            for (AiAndroidEntity b : l.getEntitiesOfClass(AiAndroidEntity.class, new net.minecraft.world.phys.AABB(spot).inflate(40), b -> b.isOwner(ana())))
                for (int i = 0; i < b.backpack().getContainerSize(); i++) if (b.backpack().getItem(i).is(Items.NETHER_STAR)) n += b.backpack().getItem(i).getCount();
            if (n != 1 && timer == 100) say("estrelas: " + n);
            return n == 1;
        }));
    }
}

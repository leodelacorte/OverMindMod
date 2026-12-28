package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.AndroidSkinStationBlockEntity;
import com.modtek.surgery.BodyUnit;
import com.modtek.surgery.PlayerBodyState;
import com.modtek.surgery.Rig;
import com.modtek.surgery.Rig.Module;
import com.modtek.surgery.RigEffects;
import com.modtek.surgery.RigPowers;
import com.modtek.surgery.RigWork;
import com.modtek.surgery.RobotBody;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Modulos e nucleos do corpo robotico. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ModulosTests {
    private static final String BOX = "caixa_teste";

    private ModulosTests() {}

    private static AiAndroidEntity bot(GameTestHelper h, BlockPos at, ServerPlayer owner, int ai) {
        AiAndroidEntity b = ModEntities.AI_ANDROID.get().create(h.getLevel());
        BlockPos p = h.absolutePos(at);
        b.moveTo(p.getX() + .5, p.getY(), p.getZ() + .5);
        b.applyIdentity("Aurora", ai, com.modtek.ai.AiPersonality.ANALYST, 0xFF35D6F0, 0xFFAFF4FF, owner.getUUID());
        h.getLevel().addFreshEntity(b);
        return b;
    }

    @GameTest(template = BOX)
    public static void processamentoObrigaAEscolher(GameTestHelper h) {
        Rig r = Rig.NONE.withAi(4).withCore(3);
        for (Module m : Module.values()) r = r.with(m, Rig.MAX_LEVEL, true);
        h.assertTrue(r.used() > r.cpu(), "da para ligar tudo no maximo");
        Rig f = r.fit();
        h.assertTrue(f.used() <= f.cpu() && f.level(Module.HOME) == 4 && !f.on(Module.HOME), "nao desligou, ou perdeu o modulo");
        h.assertTrue(Rig.load(f.save()).equals(f), "mudou ao salvar");
        for (String bad : new String[]{null, "", "9", "xx", "4", "99zzzzzz", "-1000000"}) h.assertTrue(Rig.load(bad).used() <= 99, "texto estragado quebrou");
        h.succeed();
    }

    /** Gasta e devolve certo; o que esta montado segue o corpo para dentro, para fora, no disco e quando ele quebra. */
    @GameTest(template = BOX)
    public static void modulosSeguemOCorpo(GameTestHelper h) {
        ServerPlayer p = PoderesTests.player(h, new BlockPos(3, 2, 3));
        PlayerBodyState.enterBody(p, null);
        var inv = p.getInventory();
        inv.add(new ItemStack(com.modtek.surgery.Rig.Module.SHIELD.item(), 3));
        inv.add(new ItemStack(ModItems.CORE_SUPERCAPACITOR.get()));
        h.assertTrue(RigWork.commit(p, p, RigWork.INSTALL, 1) && RigWork.commit(p, p, RigWork.INSTALL, 1), "nao montou 2 Mk");
        h.assertTrue(inv.countItem(com.modtek.surgery.Rig.Module.SHIELD.item()) == 1 && !RigWork.commit(p, p, RigWork.INSTALL, 1), "Mk3 pede 2 e so havia 1");
        h.assertTrue(RigWork.commit(p, p, RigWork.CORE, 1) && RobotBody.capacity(p) == 1_000_000 && inv.countItem(ModItems.CORE_SUPERCAPACITOR.get()) == 0, "nucleo");
        RobotBody.setBattery(p, 900_000);
        AiAndroidEntity b = BodyUnit.leave(p, p.position(), 0);
        h.assertTrue(b.rig().level(Module.SHIELD) == 2 && b.rig().core() == 1 && b.energy() == 900_000, "o corpo saiu sem as pecas: " + b.rig().save() + " " + b.energy());
        h.assertTrue(Rig.of(p).equals(Rig.NONE) && !RigWork.commit(p, p, RigWork.REMOVE, 1), "o humano ficou com as pecas");
        CompoundTag t = new CompoundTag();
        b.addAdditionalSaveData(t);
        AiAndroidEntity copy = ModEntities.AI_ANDROID.get().create(h.getLevel());
        copy.readAdditionalSaveData(t);
        h.assertTrue(copy.rig().equals(b.rig()) && copy.energy() == 900_000, "o disco esqueceu");
        h.assertTrue(RigWork.contents(b).stream().mapToInt(ItemStack::getCount).sum() == 3, "ao quebrar nao devolve 1 nucleo e 2 modulos");
        h.assertTrue(RigWork.commit(p, b, RigWork.REMOVE, 1) && inv.countItem(com.modtek.surgery.Rig.Module.SHIELD.item()) == 3, "desmontar nao devolveu tudo");
        h.assertTrue(RigWork.commit(p, b, RigWork.CORE, 0) && b.energy() == AiAndroidEntity.MAX_ENERGY && inv.countItem(ModItems.CORE_SUPERCAPACITOR.get()) == 1, "voltar a bateria");
        h.succeed();
    }

    /** O escudo segura antes da vida, quebra, espera e volta gastando FE; sem carga nao existe. */
    @GameTest(template = BOX)
    public static void escudoGastaEnergiaAntesDaVida(GameTestHelper h) {
        ServerPlayer p = PoderesTests.player(h, new BlockPos(1, 2, 1));
        AiAndroidEntity b = bot(h, new BlockPos(4, 2, 4), p, 4);
        b.setNoAi(true);
        b.setRig(Rig.NONE.withAi(4).with(Module.SHIELD, 1, true));
        b.setEnergy(90_000);
        for (int i = 0; i < 40; i++) RigEffects.second(b);
        h.assertTrue(RigEffects.shield(b) == 20 && b.energy() == 90_000 - 20 * RigEffects.SHIELD_FE, "nao carregou certo: " + RigEffects.shield(b) + " " + b.energy());
        float hp = b.getHealth();
        b.hurt(h.getLevel().damageSources().magic(), 5);
        h.assertTrue(b.getHealth() == hp && RigEffects.shield(b) < 20, "a vida caiu com escudo");
        RigEffects.second(b);
        h.assertTrue(RigEffects.shield(b) < 20, "voltou sem esperar");
        b.invulnerableTime = 0;
        b.hurt(h.getLevel().damageSources().magic(), 30);
        h.assertTrue(b.getHealth() < hp && RigEffects.shield(b) == 0, "deveria quebrar e passar o resto");
        b.setEnergy(0);
        h.assertTrue(RigEffects.shieldMax(b) == 0, "escudo sem carga");
        h.succeed();
    }

    /** A cabine solda: os itens so saem no fim, e o jogador sai andando. */
    @GameTest(template = BOX, timeoutTicks = 200)
    public static void cabineMontaOModulo(GameTestHelper h) {
        BlockPos at = new BlockPos(5, 2, 5);
        h.setBlock(at, ModBlocks.ANDROID_SKIN_STATION.get());
        var be = (AndroidSkinStationBlockEntity) h.getBlockEntity(at);
        ServerPlayer p = PoderesTests.player(h, new BlockPos(5, 2, 2));
        h.assertTrue("nobody".equals(be.rig(p, RigWork.INSTALL, 0)), "sem corpo deveria avisar");
        AiAndroidEntity b = bot(h, new BlockPos(5, 2, 2), p, 2);
        h.assertTrue("missing".equals(be.rig(p, RigWork.INSTALL, 0)), "montou sem item");
        p.getInventory().add(new ItemStack(com.modtek.surgery.Rig.Module.SENSOR.item()));
        h.assertTrue(be.rig(p, RigWork.INSTALL, 0) == null && "busy".equals(be.rig(p, RigWork.INSTALL, 0)), "nao comecou, ou comecou duas vezes");
        h.assertTrue(p.getInventory().countItem(com.modtek.surgery.Rig.Module.SENSOR.item()) == 1, "gastou antes da hora");
        h.succeedWhen(() -> h.assertTrue(b.rig().level(Module.SENSOR) == 1 && p.getInventory().countItem(com.modtek.surgery.Rig.Module.SENSOR.item()) == 0, "nao montou"));
    }

    // ------------------------------------------------------------------ fase 2
    private static ServerPlayer robot(GameTestHelper h, BlockPos at, float yaw, float pitch, Module m, int lv) {
        // o jogador falso do Forge ignora teleporte; este obedece
        ServerPlayer p = new net.minecraftforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "robo")) {
            @Override public void teleportTo(double x, double y, double z) { setPos(x, y, z); }

            @Override public void teleportTo(net.minecraft.server.level.ServerLevel l, double x, double y, double z, float yaw, float pitch) { setPos(x, y, z); }
        };
        p.getAbilities().instabuild = false;
        PlayerBodyState.enterBody(p, null);
        Rig.set(p, Rig.NONE.withAi(4).withCore(3).with(m, lv, true));
        RobotBody.setBattery(p, 200_000_000);
        look(p, h, at, yaw, pitch);
        return p;
    }

    private static void look(ServerPlayer p, GameTestHelper h, BlockPos at, float yaw, float pitch) {
        var v = h.absolutePos(at).getCenter();
        p.moveTo(v.x, v.y - .5, v.z, yaw, pitch);
        p.setYHeadRot(yaw);
    }

    private static String use(ServerPlayer p, Module m) {
        p.getPersistentData().remove("ModTekModWait");
        return RigPowers.use(p, m);
    }

    private static net.minecraft.world.entity.Mob mob(GameTestHelper h, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type, BlockPos at) {
        var z = type.create(h.getLevel());
        z.setNoAi(true);
        var v = h.absolutePos(at).getCenter();
        z.moveTo(v.x, v.y - .5, v.z, 0, 0);
        h.getLevel().addFreshEntity(z);
        return z;
    }

    @GameTest(template = BOX)
    public static void brocaCavaAreaEVeio(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 1), 0, 0, Module.DRILL, 2);
        for (int x = 2; x <= 4; x++) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, 4), net.minecraft.world.level.block.Blocks.STONE);
        h.setBlock(new BlockPos(2, 2, 4), net.minecraft.world.level.block.Blocks.CHEST);
        BlockPos mid = new BlockPos(3, 3, 4);
        h.assertTrue(p.hasCorrectToolForDrops(h.getBlockState(mid)), "mao vazia deveria furar pedra");
        p.gameMode.destroyBlock(h.absolutePos(mid));
        h.assertTrue(!h.getBlockState(new BlockPos(4, 4, 4)).isAir(), "desligada quebrou a volta");
        h.setBlock(mid, net.minecraft.world.level.block.Blocks.STONE);
        h.assertTrue(use(p, Module.DRILL) == null && RigPowers.drill(p) == RigPowers.AREA, "nao foi para 3x3");
        int fe = RobotBody.battery(p);
        p.gameMode.destroyBlock(h.absolutePos(mid));
        h.assertTrue(h.getBlockState(new BlockPos(4, 4, 4)).isAir() && h.getBlockState(new BlockPos(3, 2, 4)).isAir(), "3x3 nao abriu");
        h.assertTrue(h.getBlockState(new BlockPos(2, 2, 4)).is(net.minecraft.world.level.block.Blocks.CHEST), "quebrou o bau");
        h.assertTrue(RobotBody.battery(p) == fe - 700, "gasto errado: " + (fe - RobotBody.battery(p)));
        h.assertTrue(use(p, Module.DRILL) == null && RigPowers.drill(p) == RigPowers.VEIN, "nao foi para veio");
        BlockPos[] vein = {new BlockPos(3, 3, 4), new BlockPos(4, 4, 4), new BlockPos(5, 4, 5), new BlockPos(5, 5, 6)};
        for (BlockPos q : vein) h.setBlock(q, net.minecraft.world.level.block.Blocks.COAL_ORE);
        h.setBlock(new BlockPos(3, 2, 4), net.minecraft.world.level.block.Blocks.STONE);
        p.gameMode.destroyBlock(h.absolutePos(vein[0]));
        for (BlockPos q : vein) h.assertTrue(h.getBlockState(q).isAir(), "sobrou minerio do veio");
        h.assertTrue(!h.getBlockState(new BlockPos(3, 2, 4)).isAir(), "o veio levou a pedra");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void plasmaGarraESolda(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 1), 0, 0, Module.PLASMA, 1);
        var z = mob(h, net.minecraft.world.entity.EntityType.HUSK, new BlockPos(3, 2, 6));
        h.assertTrue(use(p, Module.PLASMA) == null && z.getHealth() < z.getMaxHealth() && z.isOnFire(), "o tiro nao feriu");
        h.assertTrue("wait".equals(RigPowers.use(p, Module.PLASMA)), "atirou sem esperar");
        Rig.set(p, Rig.of(p).with(Module.CLAW, 1, true).with(Module.WELDER, 2, true));
        h.assertTrue(use(p, Module.CLAW) == null && z.getDeltaMovement().z < -.3, "a garra nao puxou o monstro");
        z.discard();
        h.setBlock(new BlockPos(3, 3, 5), net.minecraft.world.level.block.Blocks.IRON_BLOCK);
        h.assertTrue(use(p, Module.CLAW) == null && h.getBlockState(new BlockPos(3, 3, 5)).isAir() && p.getInventory().countItem(net.minecraft.world.item.Items.IRON_BLOCK) == 1, "a garra nao trouxe o bloco");
        h.setBlock(new BlockPos(3, 3, 5), net.minecraft.world.level.block.Blocks.OBSIDIAN);
        h.assertTrue("too_heavy".equals(use(p, Module.CLAW)), "Mk1 puxou obsidiana");
        ItemStack pick = new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
        pick.setDamageValue(100);
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, pick);
        h.assertTrue(use(p, Module.WELDER) == null && p.getOffhandItem().getDamageValue() == 75, "a solda nao consertou: " + p.getOffhandItem().getDamageValue());
        RobotBody.setBattery(p, 10);
        h.assertTrue("no_power".equals(use(p, Module.PLASMA)), "atirou sem carga");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void saltoERetornoABase(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 1), 0, 0, Module.BLINK, 1);
        for (int x = 0; x < 8; x++) for (int y = 2; y < 6; y++) h.setBlock(new BlockPos(x, y, 6), net.minecraft.world.level.block.Blocks.STONE);
        double from = p.getZ(), wall = h.absolutePos(new BlockPos(3, 2, 6)).getZ();
        h.assertTrue(use(p, Module.BLINK) == null && p.getZ() > from + 2 && p.getBoundingBox().maxZ <= wall && h.getLevel().noCollision(p), "parou em " + (p.getZ() - from));
        Rig.set(p, Rig.of(p).with(Module.HOME, 1, true));
        h.assertTrue("home_none".equals(use(p, Module.HOME)), "voltou sem base");
        p.setShiftKeyDown(true);
        h.assertTrue(use(p, Module.HOME) == null, "nao marcou");
        p.setShiftKeyDown(false);
        double base = p.getZ();
        look(p, h, new BlockPos(1, 2, 1), 0, 0);
        RobotBody.setBattery(p, 100_000);
        h.assertTrue("home_power".equals(use(p, Module.HOME)), "voltou sem carga");
        RobotBody.setBattery(p, 1_000_000);
        h.assertTrue(use(p, Module.HOME) == null && Math.abs(p.getZ() - base) < .01 && RobotBody.battery(p) == 600_000, "nao voltou, ou cobrou errado");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void blindagemEAutodestruicao(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3), 0, 0, Module.SUIT, 1);
        var d = h.getLevel().damageSources();
        AiAndroidEntity b = bot(h, new BlockPos(6, 2, 6), p, 4);
        b.setNoAi(true);
        b.setEnergy(90_000);
        b.setRig(Rig.NONE.withAi(4).with(Module.SUIT, 1, true));
        float hp = b.getHealth();
        b.hurt(d.lava(), 6);
        h.assertTrue(b.getHealth() == hp, "a lava feriu com blindagem");
        b.hurt(d.wither(), 6);
        h.assertTrue(b.getHealth() < hp, "Mk1 nao deveria segurar o definhar");
        b.discard();
        Rig.set(p, Rig.of(p).with(Module.BLAST, 2, true));
        var z = mob(h, net.minecraft.world.entity.EntityType.HUSK, new BlockPos(5, 2, 3));
        h.setBlock(new BlockPos(3, 2, 5), net.minecraft.world.level.block.Blocks.GLASS);
        RobotBody.setBattery(p, 1_000);
        h.assertTrue("blast_power".equals(use(p, Module.BLAST)), "armou sem carga");
        RobotBody.setBattery(p, RobotBody.capacity(p));
        h.assertTrue(use(p, Module.BLAST) == null && z.isAlive() && RobotBody.battery(p) > 0, "explodiu sem confirmar");
        h.assertTrue(use(p, Module.BLAST) == null && !z.isAlive() && RobotBody.battery(p) == 0 && p.isAlive() && p.getHealth() <= 2, "a explosao falhou");
        h.assertTrue(h.getBlockState(new BlockPos(3, 2, 5)).is(net.minecraft.world.level.block.Blocks.GLASS), "quebrou bloco");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void imaCarregadorEAgua(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(2, 2, 2), 0, 0, Module.MAGNET, 1);
        Rig.set(p, Rig.of(p).with(Module.CHARGER, 2, true).with(Module.GRIP, 1, true));
        var v = h.absolutePos(new BlockPos(5, 2, 2)).getCenter();
        var item = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), v.x, v.y, v.z, new ItemStack(net.minecraft.world.item.Items.DIAMOND), 0, 0, 0);
        h.getLevel().addFreshEntity(item);
        ItemStack tool = new ItemStack(ModItems.PLASMA_MULTITOOL.get());
        com.modtek.core.item.PlasmaMultitoolItem.setEnergy(tool, 0);
        p.getInventory().add(tool);
        int fe = RobotBody.battery(p);
        p.tickCount = 20;
        RigPowers.tick(p);
        h.assertTrue(item.getDeltaMovement().x < -.3, "o ima nao puxou");
        int got = p.getInventory().items.stream().filter(s -> s.is(ModItems.PLASMA_MULTITOOL.get())).mapToInt(com.modtek.core.item.PlasmaMultitoolItem::getEnergy).sum();
        h.assertTrue(got == 5_000 && RobotBody.battery(p) == fe - 5_000, "carregou " + got);
        h.setBlock(new BlockPos(4, 2, 4), net.minecraft.world.level.block.Blocks.WATER);
        look(p, h, new BlockPos(4, 2, 4), 0, 0);
        p.setPos(p.getX(), p.getY() + .8, p.getZ());
        p.setDeltaMovement(0, -.2, 0);
        p.setOnGround(false);
        RigPowers.onMove(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p));
        h.assertTrue(p.getDeltaMovement().y >= 0 && p.onGround(), "afundou na agua");
        h.succeed();
    }
}

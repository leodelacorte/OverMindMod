package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.powers.cymatic.Resonance;
import com.modtek.powers.cymatic.ResonantBellBlockEntity;
import com.modtek.powers.echo.EchoCoilBlockEntity;
import com.modtek.powers.echo.EchoDiscItem;
import com.modtek.powers.echo.EchoRecording;
import com.modtek.powers.photonic.SolidLightBlock;
import com.modtek.sovereign.artillery.ArmWeapon;
import com.modtek.sovereign.artillery.ArtilleryServer;
import com.modtek.sovereign.artillery.WarriorServer;
import com.modtek.sovereign.energy.MetalEvents;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.event.PerkActions;
import com.modtek.sovereign.event.SovereignCrash;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerBodyState;
import com.modtek.surgery.PlayerImplants;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Poderes (luz, som, eco) e armadura do Soberano usados de verdade por um jogador simulado. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PoderesTests {
    private static final String BOX = "caixa_teste";

    private PoderesTests() {}

    static ServerPlayer player(GameTestHelper h, BlockPos at) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "poder"));
        BlockPos a = h.absolutePos(at);
        p.moveTo(a.getX() + .5, a.getY(), a.getZ() + .5, 0, 0);
        p.getAbilities().instabuild = false;
        return p;
    }

    private static ItemStack hold(ServerPlayer p, ItemStack s, int mode) {
        s.getOrCreateTag().putInt("Mode", mode);
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
        return s;
    }

    @SuppressWarnings("unchecked")
    static void tick(GameTestHelper h, BlockEntity be) {
        var t = (BlockEntityTicker<BlockEntity>) be.getBlockState().getTicker(h.getLevel(), (BlockEntityType<BlockEntity>) be.getType());
        if (t != null) t.tick(h.getLevel(), be.getBlockPos(), be.getBlockState(), be);
    }

    /** Os 6 modos da Manopla: sem chip ou sem Sinal nao fazem nada; com eles criam luz, cobram certo e a luz some sozinha. */
    @GameTest(template = BOX, timeoutTicks = 260)
    public static void luzSolidaCobraESome(GameTestHelper h) {
        BlockPos at = new BlockPos(9, 3, 4);
        for (int x = 0; x < 20; x++) for (int z = 0; z < 20; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        h.setBlock(new BlockPos(9, 3, 9), Blocks.STONE);                          // alvo dos espinhos
        ServerPlayer p = player(h, at);
        ItemStack g = hold(p, new ItemStack(ModItems.PRISM_GAUNTLET.get()), 1);
        g.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertBlockNotPresent(ModBlocks.SOLID_LIGHT.get(), at.south(3));
        PlayerImplants.data(p).install(ImplantType.PHOTONIC, 0);
        PlayerImplants.data(p).setSignal(0);
        g.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertBlockNotPresent(ModBlocks.SOLID_LIGHT.get(), at.south(3));
        for (int mode = 0; mode < 6; mode++) {
            PlayerImplants.data(p).setSignal(Integer.MAX_VALUE);
            int before = PlayerImplants.data(p).signal(), lit = count(h);
            hold(p, new ItemStack(ModItems.PRISM_GAUNTLET.get()), mode).use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            h.assertTrue(PlayerImplants.data(p).signal() < before, "modo " + mode + " saiu de graca");
            h.assertTrue(count(h) > lit, "modo " + mode + " nao criou luz");
        }
        h.succeedWhen(() -> h.assertTrue(count(h) == 0, "sobrou luz: " + count(h)));
    }

    private static int count(GameTestHelper h) {
        int n = 0;
        for (int x = 0; x < 20; x++) for (int y = 1; y < 12; y++) for (int z = 0; z < 20; z++)
            if (h.getBlockState(new BlockPos(x, y, z)).is(ModBlocks.SOLID_LIGHT.get())) n++;
        return n;
    }

    /** Luz sobre agua ou lava devolve o liquido quando acaba, mesmo depois de salvar e carregar. */
    @GameTest(template = BOX, timeoutTicks = 60)
    public static void luzDevolveALava(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5);
        for (Direction d : Direction.values()) if (d != Direction.UP) h.setBlock(p.relative(d), Blocks.STONE);
        h.setBlock(p, Blocks.LAVA);
        SolidLightBlock.weave(h.getLevel(), h.absolutePos(p), SolidLightBlock.Kind.SOLID, 10, null);
        h.assertBlockPresent(ModBlocks.SOLID_LIGHT.get(), p);
        BlockEntity be = h.getBlockEntity(p);
        be.load(be.saveWithoutMetadata());
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.LAVA, p);
            h.assertTrue(h.getLevel().getFluidState(h.absolutePos(p)).isSource(), "a lava voltou sem fonte");
        });
    }

    /** Diapasao: afina, acha o minerio, solta so ele, e a onda pega o zumbi mas poupa o lobo do dono. */
    @GameTest(template = BOX)
    public static void diapasaoSoPegaAFrequencia(GameTestHelper h) {
        ServerPlayer p = player(h, new BlockPos(8, 2, 8));
        PlayerImplants.data(p).install(ImplantType.CYMATIC, 100);
        PlayerImplants.data(p).setSignal(Integer.MAX_VALUE);
        BlockPos ore = new BlockPos(3, 3, 3);
        h.setBlock(ore, Blocks.IRON_ORE);
        h.setBlock(ore.above(), Blocks.STONE);
        ItemStack fork = hold(p, new ItemStack(ModItems.TUNING_FORK.get()), 1);
        fork.getOrCreateTag().putInt("Hz", Resonance.of(Blocks.IRON_ORE));
        BlockPos a = h.absolutePos(ore);
        fork.useOn(new net.minecraft.world.item.context.UseOnContext(p, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(a), Direction.UP, a, false)));
        h.assertBlockPresent(Blocks.AIR, ore);
        h.assertBlockPresent(Blocks.STONE, ore.above());
        var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(10, 2, 8));
        var wolf = h.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(6, 2, 8));
        wolf.setTame(true);
        wolf.setOwnerUUID(p.getUUID());
        for (LivingEntity e : new LivingEntity[]{zombie, wolf}) {
            fork = hold(p, new ItemStack(ModItems.TUNING_FORK.get()), 2);
            fork.getOrCreateTag().putInt("Hz", Resonance.of(e.getType()));
            fork.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        }
        h.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "a onda nao pegou o zumbi");
        h.assertTrue(wolf.getHealth() == wolf.getMaxHealth(), "a onda feriu o proprio lobo");
        h.killAllEntities();
        h.succeed();
    }

    /** Sino Ressonante: colhe so o trigo maduro, guarda no bau e replanta. */
    @GameTest(template = BOX, timeoutTicks = 120)
    public static void sinoColheSoMaduro(GameTestHelper h) {
        BlockPos bell = new BlockPos(8, 3, 8);
        h.setBlock(bell.below(), Blocks.CHEST);
        h.setBlock(bell, ModBlocks.RESONANT_BELL.get());
        BlockPos ripe = new BlockPos(6, 3, 8), green = new BlockPos(10, 3, 8);
        for (BlockPos c : new BlockPos[]{ripe, green}) h.setBlock(c.below(), Blocks.FARMLAND);
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        h.setBlock(ripe, wheat.getStateForAge(7));
        h.setBlock(green, wheat.getStateForAge(2));
        var be = (ResonantBellBlockEntity) h.getBlockEntity(bell);
        be.setFreq(Resonance.of(Blocks.WHEAT));
        be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).ifPresent(e -> { for (int i = 0; i < 9; i++) e.receiveEnergy(1000, false); });
        h.succeedWhen(() -> {
            h.assertTrue(((ChestBlockEntity) h.getBlockEntity(bell.below())).countItem(Items.WHEAT) == 1, "trigo nao chegou no bau");
            h.assertTrue(wheat.getAge(h.getBlockState(ripe)) < 7 && h.getBlockState(ripe).is(Blocks.WHEAT), "nao replantou");
        });
    }

    /** Eco: sem rede nao trabalha; com rede leva itens de um bau ao outro sem criar nem perder nenhum. */
    @GameTest(template = BOX, timeoutTicks = 400)
    public static void ecoLevaSemDuplicar(GameTestHelper h) {
        BlockPos coil = new BlockPos(8, 2, 8), from = new BlockPos(6, 2, 8), to = new BlockPos(10, 2, 8);
        h.setBlock(coil, ModBlocks.ECHO_COIL.get());
        h.setBlock(from, Blocks.CHEST);
        h.setBlock(to, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(from)).setItem(0, new ItemStack(Items.IRON_INGOT, 40));
        EchoRecording r = new EchoRecording();
        for (int i = 0; i < 5; i++) r.frames.add(new EchoRecording.Frame(0, 0, 0, 0));
        r.actions.add(new EchoRecording.Action(1, EchoRecording.Type.TAKE, h.absolutePos(from), Items.IRON_INGOT, 16));
        r.actions.add(new EchoRecording.Action(3, EchoRecording.Type.PUT, h.absolutePos(to), Items.IRON_INGOT, 16));
        ItemStack disc = new ItemStack(ModItems.ECHO_DISC.get());
        EchoDiscItem.store(disc, r);
        var be = (EchoCoilBlockEntity) h.getBlockEntity(coil);
        h.assertTrue(be.insert(disc) && !be.insert(disc), "a bobina deveria aceitar um disco so");
        h.runAfterDelay(80, () -> {
            var a = (ChestBlockEntity) h.getBlockEntity(from);
            h.assertTrue(a.countItem(Items.IRON_INGOT) == 40, "trabalhou sem rede");
            for (int s = 0; s < 10; s++) {                                        // forca o trabalho chamando as acoes direto
                act(h, be, r.actions.get(0));
                act(h, be, r.actions.get(1));
            }
            int moved = ((ChestBlockEntity) h.getBlockEntity(to)).countItem(Items.IRON_INGOT);
            h.assertTrue(moved == 40 && a.countItem(Items.IRON_INGOT) == 0, "moveu " + moved + " de 40");
            h.succeed();
        });
    }

    private static void act(GameTestHelper h, EchoCoilBlockEntity be, EchoRecording.Action a) {
        try {
            var m = EchoCoilBlockEntity.class.getDeclaredMethod("act", net.minecraft.server.level.ServerLevel.class, EchoRecording.Action.class);
            m.setAccessible(true);
            m.invoke(be, h.getLevel(), a);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ armadura
    private static LivingEntity dummy(GameTestHelper h, BlockPos at) {
        var z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, at);
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        z.setHealth(1000);
        z.setNoGravity(true);
        return z;
    }

    private static void run(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) {
            p.tickCount++;
            var e = new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p);
            ArtilleryServer.trigger(p, true);
            ArtilleryServer.onPlayerTick(e);
            WarriorServer.onPlayerTick(e);
        }
    }

    /** As 8 armas: gastam metal, ferem o alvo, poupam o lobo do dono e param quando o metal acaba. */
    @GameTest(template = BOX, timeoutTicks = 60)
    public static void armasGastamMetalEFerem(GameTestHelper h) {
        for (String kind : new String[]{ArmWeapon.ARTILLERY, ArmWeapon.WARRIOR}) for (ArmWeapon w : ArmWeapon.arsenal(kind)) {
            ServerPlayer p = player(h, new BlockPos(8, 2, 5));
            PlayerBodyState.enterBody(p, null);
            ItemStack chest = com.modtek.surgery.BodyArmor.part(p, EquipmentSlot.CHEST);
            chest.getOrCreateTag().putString(ArmWeapon.TAG_INJECTION, kind);
            LivingEntity z = dummy(h, new BlockPos(8, 2, 7));
            var wolf = h.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(9, 2, 7));
            wolf.setTame(true);
            wolf.setOwnerUUID(p.getUUID());
            ArtilleryServer.select(p, w.ordinal());
            h.assertTrue(ArmWeapon.equipped(p) == w, w + " nao montou");
            float metal = MetalReserve.get(chest);
            run(p, 150);
            h.assertTrue(MetalReserve.get(chest) < metal, w + " atirou de graca");
            h.assertTrue(z.getHealth() < 1000, w + " nao feriu o alvo");
            h.assertTrue(wolf.getHealth() == wolf.getMaxHealth(), w + " feriu o lobo do dono");
            run(p, 1);
            MetalReserve.set(chest, 0);
            for (int i = 0; i < 200; i++) run(p, 1);
            float left = z.getHealth();
            run(p, 100);
            h.assertTrue(z.getHealth() == left, w + " atira sem metal");
            z.discard();
            wolf.discard();
            p.discard();
        }
        h.succeed();
    }

    /** Voo gasta metal, sem metal nao voa, e a batida so vale na velocidade que o servidor mediu. */
    @GameTest(template = BOX)
    public static void vooEBatidaSaoHonestos(GameTestHelper h) {
        ServerPlayer p = player(h, new BlockPos(8, 5, 8));
        PlayerBodyState.enterBody(p, null);
        ItemStack chest = com.modtek.surgery.BodyArmor.part(p, EquipmentSlot.CHEST);
        p.getAbilities().flying = true;
        float full = MetalReserve.get(chest);
        p.tickCount = 10;
        MetalEvents.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
        h.assertTrue(MetalReserve.get(chest) < full, "voou de graca");
        h.setBlock(new BlockPos(8, 5, 11), Blocks.DIRT);
        float metal = MetalReserve.get(chest);
        SovereignCrash.track(p, 100);
        SovereignCrash.track(p, 101);
        SovereignCrash.trigger(p, 3.2f);                                       // parado, cliente mentindo
        h.assertTrue(MetalReserve.get(chest) == metal, "batida falsa aceita");
        p.setPos(p.getX(), p.getY(), p.getZ() - 2);
        SovereignCrash.track(p, 102);
        SovereignCrash.trigger(p, 2f);
        h.assertTrue(MetalReserve.get(chest) < metal, "batida de verdade ignorada");
        MetalReserve.set(chest, 0);
        h.assertTrue(!com.modtek.sovereign.item.SovereignArmorItem.canArmorFly(p), "voa sem metal");
        h.killAllEntities();
        h.succeed();
    }

    /** Coracoes de metal seguram a morte (o pacote deles derrubava o servidor); marcar e coletar funcionam. */
    @GameTest(template = BOX)
    public static void coracaoMarcaEColetor(GameTestHelper h) {
        ServerPlayer p = player(h, new BlockPos(8, 2, 5));
        PlayerBodyState.enterBody(p, null);
        h.killAllEntities();                                                     // sobras de outro teste no mesmo lugar
        LivingEntity z = dummy(h, new BlockPos(8, 2, 9));
        com.modtek.sovereign.event.TargetMarking.mark(p);
        h.assertTrue(com.modtek.sovereign.event.TargetMarking.marked(p).contains(z) && z.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "nao marcou o alvo: mira=" + ArtilleryServer.aimed(p) + " marcados=" + com.modtek.sovereign.event.TargetMarking.marked(p) + " z=" + z + " completo=" + com.modtek.sovereign.item.SovereignArmorItem.hasFullSet(p));
        var item = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), p.getX() + 4, p.getY(), p.getZ(), new ItemStack(Items.DIAMOND));
        item.setNoPickUpDelay();
        h.getLevel().addFreshEntity(item);
        com.modtek.sovereign.sentinel.SentinelServer.toggleCollect(p);
        com.modtek.sovereign.sentinel.SentinelServer.onTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
        h.assertTrue(item.getDeltaMovement().x < -0.1, "coletor nao puxou o item");
        com.modtek.sovereign.network.ModNetworking.sendToTracking(p, new com.modtek.sovereign.network.ModNetworking.FxPacket(0, 0, 0, 0, 0, 0, 0, 0, 1));
        h.killAllEntities();
        h.succeed();
    }

    /** Sobrecarga fere o zumbi, poupa o lobo do dono, cobra metal e respeita a recarga. O reparo conserta e cobra. */
    @GameTest(template = BOX)
    public static void sobrecargaEReparo(GameTestHelper h) {
        ServerPlayer p = player(h, new BlockPos(8, 2, 8));
        PlayerBodyState.enterBody(p, null);
        ItemStack chest = com.modtek.surgery.BodyArmor.part(p, EquipmentSlot.CHEST);
        LivingEntity z = dummy(h, new BlockPos(10, 2, 8));
        var wolf = h.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(6, 2, 8));
        wolf.setTame(true);
        wolf.setOwnerUUID(p.getUUID());
        PerkActions.overload(p);
        float hp = z.getHealth(), metal = MetalReserve.get(chest);
        h.assertTrue(hp < 1000 && metal < MetalReserve.MAX, "sobrecarga sem efeito ou de graca");
        h.assertTrue(wolf.getHealth() == wolf.getMaxHealth(), "sobrecarga feriu o lobo do dono");
        z.invulnerableTime = 0;
        PerkActions.overload(p);
        h.assertTrue(z.getHealth() == hp && MetalReserve.get(chest) == metal, "sobrecarga sem recarga");
        chest.setDamageValue(50);
        PerkActions.startRepair(p);
        for (int i = 0; i < 80; i++) PerkActions.onTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
        h.assertTrue(chest.getDamageValue() == 0 && MetalReserve.get(chest) < metal, "reparo: " + chest.getDamageValue());
        h.killAllEntities();
        h.succeed();
    }
}

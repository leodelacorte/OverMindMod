package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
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

/** Armadura do Soberano usados de verdade por um jogador simulado. */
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

    @SuppressWarnings("unchecked")
    static void tick(GameTestHelper h, BlockEntity be) {
        var t = (BlockEntityTicker<BlockEntity>) be.getBlockState().getTicker(h.getLevel(), (BlockEntityType<BlockEntity>) be.getType());
        if (t != null) t.tick(h.getLevel(), be.getBlockPos(), be.getBlockState(), be);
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

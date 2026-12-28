package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiAssistant;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.AiPower;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.ModBlocks;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Os cinco poderes dos chips, o Foco e as frases que soltam o poder. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PoderDaIaTests {
    private static final String BOX = "caixa_teste";
    private static final BlockPos AT = new BlockPos(3, 2, 3);

    private PoderDaIaTests() {}

    private static ServerPlayer at(GameTestHelper h, BlockPos q) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "poder"));
        var v = h.absolutePos(q).getCenter();
        p.moveTo(v.x, v.y - .5, v.z, 0, 0);
        return p;
    }

    private static AiPower.Result fire(GameTestHelper h, AiPersonality c, int v, ServerPlayer p) { return AiPower.fire(h.getLevel(), h.absolutePos(AT), c, v, p); }

    @GameTest(template = BOX)
    public static void frasesDoPoder(GameTestHelper h) {
        var s = com.modtek.datacenter.os.OsState.empty();
        for (String q : new String[]{"usa seu poder", "use seu poder", "solta o poder", "ativa o poder do chip", "use your power", "qual é o seu poder?", "what is your power?"}) {
            var r = AiAssistant.answerAll(q, 1, s).get(0);
            h.assertTrue(r.effect() == AiAssistant.Effect.USE_POWER && r.index() == (q.endsWith("?") ? 1 : 0), "nao entendeu: " + q + " -> " + r.effect() + " " + r.index());
        }
        for (String q : new String[]{"what is my power usage?", "o que você pode fazer?", "how do I get more power?", "quero poder voar", "what is your power consumption?"})
            h.assertTrue(AiAssistant.answerAll(q, 4, s).get(0).effect() != AiAssistant.Effect.USE_POWER, "soltou o poder sem pedir: " + q);
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void analistaAchaMinerio(GameTestHelper h) {
        h.setBlock(AT.east(2), Blocks.DIAMOND_ORE);
        var r = fire(h, AiPersonality.ANALYST, 1, at(h, AT.above()));
        h.assertTrue(r.spent(), "nao achou o diamante");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void engenheiroConserta(GameTestHelper h) {
        ServerPlayer p = at(h, AT.above());
        h.assertTrue(!fire(h, AiPersonality.ENGINEER, 1, p).spent(), "gastou sem nada quebrado");
        ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.setDamageValue(1000);
        p.getInventory().setItem(0, pick);
        h.assertTrue(fire(h, AiPersonality.ENGINEER, 2, p).spent() && pick.getDamageValue() == 1000 - 1561 * 2 / 4, "conserto errado: " + pick.getDamageValue());
        h.assertTrue(fire(h, AiPersonality.ENGINEER, 4, p).spent() && pick.getDamageValue() == 0, "v4 nao consertou tudo");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void sentinelaPoupaAmigos(GameTestHelper h) {
        var husk = h.spawnWithNoFreeWill(EntityType.HUSK, AT.east());
        var named = h.spawnWithNoFreeWill(EntityType.HUSK, AT.west());
        named.setCustomName(net.minecraft.network.chat.Component.literal("Bob"));
        var cow = h.spawnWithNoFreeWill(EntityType.COW, AT.north());
        h.assertTrue(fire(h, AiPersonality.SENTINEL, 4, at(h, AT)).spent(), "nao atacou");
        h.assertTrue(!husk.isAlive(), "o monstro sobreviveu a 24 de dano: " + husk.getHealth());
        h.assertTrue(named.getHealth() == named.getMaxHealth() && cow.getHealth() == cow.getMaxHealth(), "acertou quem nao devia");
        named.discard();
        cow.discard();
        h.succeed();
    }

    /** O dominado larga o jogador, ataca outro monstro e volta ao normal quando o tempo acaba. */
    @GameTest(template = BOX, timeoutTicks = 420)
    public static void caoticoFazBrigarem(GameTestHelper h) {
        var a = h.spawn(EntityType.HUSK, AT);
        ServerPlayer p = at(h, AT.above());
        h.assertTrue(fire(h, AiPersonality.CHAOTIC, 1, p).spent() && AiPower.hacked(a), "nao dominou");
        var b = h.spawnWithNoFreeWill(EntityType.HUSK, AT.east(2));   // parado: senao sai atras do androide do teste vizinho
        a.setTarget(p);
        h.assertTrue(a.getTarget() == b, "dominado mirou em " + a.getTarget());
        var golem = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, AT.north(2));
        a.setTarget(golem);
        h.assertTrue(a.getTarget() == b, "dominado mirou no golem");
        golem.discard();
        h.runAfterDelay(200, () -> h.assertTrue(b.getHealth() < b.getMaxHealth() || !b.isAlive(), "ninguem apanhou"));
        h.runAfterDelay(330, () -> {
            h.assertTrue(!AiPower.hacked(a), "ficou dominado para sempre");
            a.discard();
            b.discard();
            h.succeed();
        });
    }

    @GameTest(template = BOX)
    public static void companheiroTrazParaCasa(GameTestHelper h) {
        h.setBlock(AT, ModBlocks.AI_TERMINAL.get());
        BlockPos home = h.absolutePos(AT);
        double[] to = new double[3];
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "longe")) {
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel l, double x, double y, double z, float yr, float xr) { to[0] = x; to[1] = y; to[2] = z; }
        };
        p.moveTo(home.getX() + 100, home.getY(), home.getZ(), 0, 0);
        p.setHealth(4);
        h.assertTrue(fire(h, AiPersonality.COMPANION, 2, p).spent(), "nao resgatou");
        h.assertTrue(p.getHealth() == 16f, "cura errada: " + p.getHealth());
        h.assertTrue(home.distToCenterSqr(to[0], to[1], to[2]) < 40, "largou longe de casa");
        h.assertTrue(h.getLevel().getBlockState(BlockPos.containing(to[0], to[1], to[2])).getCollisionShape(h.getLevel(), BlockPos.containing(to[0], to[1], to[2])).isEmpty(), "largou dentro de um bloco");
        h.succeed();
    }

    /** Sem chip, desligada ou sem Foco nao sai nada; o Foco sobrevive a salvar e zera ao trocar de chip. */
    @GameTest(template = BOX)
    public static void focoTemRegras(GameTestHelper h) {
        h.setBlock(AT, ModBlocks.AI_TERMINAL.get());
        var t = (AiTerminalBlockEntity) h.getBlockEntity(AT);
        ServerPlayer p = at(h, AT.above());
        p.getInventory().setItem(0, damaged());
        t.usePower(p);
        t.installChip(AiPersonality.ENGINEER, 2);
        var n = t.saveWithoutMetadata();
        n.putInt("Focus", 5000);
        t.load(n);
        h.assertTrue(t.focus() == AiPower.FULL, "Foco passou do limite");
        t.usePower(p);
        h.assertTrue(p.getInventory().getItem(0).getDamageValue() == 1000 && t.focus() == AiPower.FULL, "funcionou desligada");
        t.installChip(AiPersonality.SENTINEL, 2);
        h.assertTrue(t.focus() == 0, "trocar de chip guardou o Foco");
        h.assertTrue(AiPower.gain(0, 2) == 0 && AiPower.gain(1, 2) == 10 && AiPower.gain(4, 2) == 25 && AiPower.gain(4, 3) == 30, "ritmo do Foco");
        h.succeed();
    }

    private static ItemStack damaged() {
        ItemStack s = new ItemStack(Items.DIAMOND_PICKAXE);
        s.setDamageValue(1000);
        return s;
    }
}

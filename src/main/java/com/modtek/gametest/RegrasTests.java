package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiCommands;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.AiWords;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.core.ModBlocks;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.modtek.datacenter.os.OsState;
import com.modtek.machines.MonitoredPlant;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.surgery.BodyArmor;
import com.modtek.surgery.PlayerBodyState;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Regras novas da Fase 1 de qualidade: permissao, confirmacao, chip, prazo e reposicao de metal. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegrasTests {
    private static final String BOX = "caixa_teste";

    private RegrasTests() {}

    /** Intruso barrado por texto; com a senha entra; "desliga tudo" so vale depois do "sim"; Terminal vizinho nao manda. */
    @GameTest(template = BOX)
    public static void firewallValeParaTextoEPedeSim(GameTestHelper h) {
        var lvl = h.getLevel();
        BlockPos tp = new BlockPos(2, 2, 2), wp = new BlockPos(4, 2, 2), np = new BlockPos(6, 2, 6);
        h.setBlock(tp, ModBlocks.AI_TERMINAL.get());
        h.setBlock(wp, ModBlocks.WIND_TURBINE.get());
        h.setBlock(np, ModBlocks.AI_TERMINAL.get());
        var t = (AiTerminalBlockEntity) h.getBlockEntity(tp);
        var neighbour = (AiTerminalBlockEntity) h.getBlockEntity(np);
        var plant = (MonitoredPlant) h.getBlockEntity(wp);
        java.util.function.BooleanSupplier on = () -> !h.getBlockEntity(wp).saveWithoutMetadata().getBoolean("Brake");
        ServerPlayer owner = FakePlayerFactory.get(lvl, new GameProfile(UUID.randomUUID(), "dono"));
        ServerPlayer guest = FakePlayerFactory.get(lvl, new GameProfile(UUID.randomUUID(), "visita"));
        var net = ModNetworkSavedData.get(lvl.getServer());
        String dim = lvl.dimension().location().toString();
        long pos = t.getBlockPos().asLong();
        net.setOwner(dim, pos, owner.getUUID());
        net.setOwner(dim, neighbour.getBlockPos().asLong(), guest.getUUID());
        plant.plantSetRunning(true);
        h.assertTrue(on.getAsBoolean(), "a turbina deveria estar ligada");
        OsState s = DefeitosTests.state(4, List.of(new OsState.Plant(Component.literal("Turbina"), h.absolutePos(wp).asLong(), 1, true, true)));
        List<Component> out = new ArrayList<>();

        AiCommands.handle(lvl, t.getBlockPos(), s, t, owner, "definir senha Abc123", out::add, false);
        h.assertTrue(net.isProtected(dim, pos), "a senha nao entrou");
        for (String order : new String[]{"desliga tudo", "sim", "desliga usina 1", "definir senha hack99", "remover senha"})
            AiCommands.handle(lvl, t.getBlockPos(), s, t, guest, order, out::add, false);
        AiCommands.handle(lvl, neighbour.getBlockPos(), s, neighbour, guest, "desliga tudo", out::add, false);
        AiCommands.handle(lvl, neighbour.getBlockPos(), s, neighbour, guest, "sim", out::add, false);
        h.assertTrue(on.getAsBoolean() && net.verifyPassword(dim, pos, "Abc123"), "o intruso mexeu na rede");

        AiCommands.handle(lvl, t.getBlockPos(), s, t, guest, "senha errada", out::add, false);
        h.assertTrue(!t.allows(guest), "senha errada deu acesso");
        AiCommands.handle(lvl, t.getBlockPos(), s, t, guest, "senha Abc123", out::add, false);
        h.assertTrue(t.allows(guest) && ModNetworkSavedData.get(lvl.getServer()).canControl(dim, pos, guest.getUUID()), "senha certa nao deu acesso");
        AiCommands.handle(lvl, t.getBlockPos(), s, t, guest, "desliga tudo", out::add, false);
        h.assertTrue(on.getAsBoolean(), "desligou sem confirmar");
        AiCommands.handle(lvl, t.getBlockPos(), s, t, guest, "sim", out::add, false);
        h.assertTrue(!on.getAsBoolean(), "o sim nao desligou");
        AiCommands.handle(lvl, t.getBlockPos(), s, t, owner, "definir senha Nova55", out::add, false);
        h.assertTrue(!t.allows(guest) && t.allows(owner), "a senha nova deveria tirar o acesso antigo");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void senhaTravaDepoisDeTresErros(GameTestHelper h) {
        var net = new ModNetworkSavedData();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        net.setOwner("d", 1, a);
        net.setPassword("d", 1, "certa");
        for (int i = 0; i < 3; i++) h.assertTrue(net.login("d", 1, b, "x", 100) == ModNetworkSavedData.Login.WRONG, "erro " + i);
        h.assertTrue(net.login("d", 1, b, "certa", 200) == ModNetworkSavedData.Login.WAIT, "deveria travar");
        h.assertTrue(net.login("d", 1, b, "certa", 700) == ModNetworkSavedData.Login.OK, "deveria liberar depois de 30 s");
        h.assertTrue(AiWords.hidePassword("definir senha certa").equals("definir senha ••••"), "a senha apareceu no chat");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void chipMudaCalorDoRack(GameTestHelper h) {
        BlockPos q = new BlockPos(2, 2, 2);
        h.setBlock(q, ModBlocks.DATACENTER_RACK.get());
        var rack = (DatacenterRackBlockEntity) h.getBlockEntity(q);
        var inv = rack.items();
        {
            for (var item : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
                ItemStack left = new ItemStack(item);
                if (com.modtek.datacenter.HardwarePart.of(left) == null) continue;
                for (int i = 0; i < inv.getSlots() && !left.isEmpty(); i++) left = inv.insertItem(i, left, false);
            }
        }
        float base = rack.heatPerTick();
        h.assertTrue(base > 0, "o rack de teste ficou sem pecas");
        rack.markChip(AiPersonality.ANALYST.rackHeatMultiplier());
        h.assertTrue(rack.heatPerTick() < base, "Analista deveria esquentar menos");
        rack.markChip(AiPersonality.CHAOTIC.rackHeatMultiplier());
        h.assertTrue(rack.heatPerTick() > base, "Caotico deveria esquentar mais");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void prazoDoCorpoParaForaDoServidor(GameTestHelper h) {
        Player p = h.makeMockPlayer();
        PlayerBodyState.enterBody(p, null);
        long now = h.getLevel().getGameTime(), left = PlayerBodyState.originalExpireTick(p) - (now + 1000);
        PlayerBodyState.pauseDeadline(p, now + 1000);
        PlayerBodyState.resumeDeadline(p, now + 500_000);
        h.assertTrue(PlayerBodyState.originalExpireTick(p) - (now + 500_000) == left, "o prazo correu com o jogador fora");
        h.succeed();
    }

    /** Morrer ou sair e entrar de novo nao recarrega o metal; o lingote certo recarrega. */
    @GameTest(template = BOX)
    public static void corpoGuardaMetalEAceitaLingote(GameTestHelper h) {
        Player p = h.makeMockPlayer();
        PlayerBodyState.enterBody(p, null);
        MetalReserve.set(com.modtek.surgery.BodyArmor.part(p, EquipmentSlot.CHEST), 200);
        PlayerBodyState.exitBody(p);
        PlayerBodyState.enterBody(p, null);
        h.assertTrue(MetalReserve.get(com.modtek.surgery.BodyArmor.part(p, EquipmentSlot.CHEST)) == 200, "trocar de corpo recarregou o metal");
        BodyArmor.onDeath(new net.minecraftforge.event.entity.living.LivingDeathEvent(p, p.damageSources().genericKill()));
        Player again = h.makeMockPlayer();
        PlayerBodyState.copy(p, again);
        BodyArmor.ensure(again);
        ItemStack chest = com.modtek.surgery.BodyArmor.part(again, EquipmentSlot.CHEST);
        h.assertTrue(BodyArmor.isPart(chest) && MetalReserve.get(chest) == 200, "renasceu sem o corpo certo");
        h.assertTrue(BodyArmor.refill(again, new ItemStack(Items.GOLD_INGOT)) < 0 && BodyArmor.refill(again, new ItemStack(Items.IRON_INGOT)) == 30, "reposicao de metal");
        h.succeed();
    }
}

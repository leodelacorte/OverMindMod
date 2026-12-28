package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.ai.builder.AiBlueprintLibrary;
import com.modtek.robotics.DroneDockBlockEntity;
import com.modtek.surgery.AdvancedSurgeryStationBlockEntity;
import com.modtek.surgery.PlayerBodyState;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Queda de energia no servidor no pior momento, e dois jogadores mexendo na mesma coisa: nada se perde nem duplica. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class QuedasTests {
    private static final String BOX = "caixa_teste";
    private static final BlockPos P = new BlockPos(8, 3, 8);

    private QuedasTests() {}

    /** Como fechar e abrir o servidor: a maquina nova nasce so do que foi salvo. */
    private static BlockEntity restart(GameTestHelper h, BlockPos at) {
        BlockEntity old = h.getBlockEntity(at);
        CompoundTag saved = old.saveWithFullMetadata();
        BlockEntity fresh = BlockEntity.loadStatic(old.getBlockPos(), old.getBlockState(), saved);
        h.getLevel().removeBlockEntity(old.getBlockPos());
        h.getLevel().setBlockEntity(fresh);
        return fresh;
    }

    private static List<Block> machines() {
        List<Block> out = new ArrayList<>();
        for (Block b : ForgeRegistries.BLOCKS) if (b instanceof EntityBlock && ForgeRegistries.BLOCKS.getKey(b).getNamespace().equals(ModTek.MOD_ID)) out.add(b);
        return out;
    }

    /** Toda maquina com energia, itens e liquido, depois de alguns ticks: salvar, carregar e salvar de novo da o mesmo. */
    @GameTest(template = BOX)
    public static void todaMaquinaSobreviveAoReinicio(GameTestHelper h) {
        List<String> bad = new ArrayList<>();
        int n = 0;
        for (Block b : machines()) {
            h.setBlock(P, b);
            BlockEntity be = h.getLevel().getBlockEntity(h.absolutePos(P));
            if (be == null) continue;
            n++;
            for (Direction d : new Direction[]{null, Direction.UP, Direction.DOWN, Direction.NORTH, Direction.EAST}) {
                be.getCapability(ForgeCapabilities.ENERGY, d).ifPresent(e -> e.receiveEnergy(1000, false));
                be.getCapability(ForgeCapabilities.ITEM_HANDLER, d).ifPresent(it -> {
                    for (Item i : ForgeRegistries.ITEMS) for (int s = 0; s < Math.min(it.getSlots(), 9); s++)
                        if (it.getStackInSlot(s).isEmpty() && it.isItemValid(s, new ItemStack(i))) it.insertItem(s, new ItemStack(i, 1), false);
                });
            }
            for (int k = 0; k < 45 && !be.isRemoved(); k++) PoderesTests.tick(h, be);
            if (!be.isRemoved()) {
                CompoundTag a = be.saveWithFullMetadata();
                CompoundTag c = restart(h, P).saveWithFullMetadata();
                if (!a.equals(c)) {
                    StringBuilder diff = new StringBuilder();
                    for (String k : a.getAllKeys()) if (!a.get(k).equals(c.get(k))) diff.append(k).append('=').append(a.get(k)).append(" -> ").append(c.get(k)).append("; ");
                    for (String k : c.getAllKeys()) if (!a.contains(k)) diff.append('+').append(k);
                    bad.add(ForgeRegistries.BLOCKS.getKey(b).getPath() + ": " + diff);
                }
            }
            h.setBlock(P, Blocks.AIR);
        }
        h.killAllEntities();
        LogUtils.getLogger().info("[QUEDA] maquinas reiniciadas: {}", n);
        for (String s : bad) LogUtils.getLogger().error("[QUEDA] {}", s.substring(0, Math.min(400, s.length())));
        h.assertTrue(bad.isEmpty(), bad.size() + " maquinas perdem dados ao reiniciar");
        h.succeed();
    }

    /** Treino da IA pela metade continua do mesmo ponto. */
    @GameTest(template = BOX)
    public static void treinoDaIaSobreviveAQueda(GameTestHelper h) {
        h.setBlock(P, ModBlocks.AI_TERMINAL.get());
        BlockEntity be = h.getBlockEntity(P);
        CompoundTag t = be.saveWithoutMetadata();
        t.putBoolean("Booted", true);
        t.putInt("Trained", 1);
        t.putInt("Target", 2);
        t.putInt("Progress", 777);
        t.putInt("Checkpoint", 600);
        be.load(t);
        be = restart(h, P);
        for (int k = 0; k < 40; k++) PoderesTests.tick(h, be);                       // os racks ainda estao ligando
        CompoundTag now = be.saveWithoutMetadata();
        h.assertTrue(now.getInt("Target") == 2 && now.getInt("Progress") == 777, "treino voltou em " + now.getInt("Progress"));
        h.succeed();
    }

    /** Obra do drone reiniciada a cada 10 blocos: termina inteira, sem pular nem cobrar bloco a mais. */
    @GameTest(template = BOX)
    public static void obraDoDroneSobreviveAQueda(GameTestHelper h) {
        BlockPos dock = new BlockPos(1, 2, 1);
        BlockPos origin = h.absolutePos(new BlockPos(10, 2, 3));
        for (var bp : AiBlueprintLibrary.all()) {
        if (bp.id().equals("farm_trigo")) continue;                              // precisa da luz andando: teste proprio abaixo
        for (int x = 0; x < 20; x++) for (int y = 2; y < 18; y++) for (int z = 0; z < 20; z++) h.getLevel().setBlock(h.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), 18);
        h.setBlock(dock, ModBlocks.DRONE_DOCK.get());
        var be = (DroneDockBlockEntity) h.getBlockEntity(dock);
        h.assertTrue(be.startJob(bp.id(), origin, Direction.NORTH, true), "obra nao comecou");
        int last = 0;
        for (int k = 0; k < 20000 && be.hasJob(); k++) {
            PoderesTests.tick(h, be);
            if (be.hasJob() && be.jobIndex() >= last + 10) {
                last = be.jobIndex();
                be = (DroneDockBlockEntity) restart(h, dock);
                h.assertTrue(be.jobIndex() == last, "voltou para o bloco " + be.jobIndex() + " em vez de " + last);
            }
        }
        h.assertTrue(!be.hasJob(), bp.id() + " parou no bloco " + be.jobIndex() + " de " + be.jobTotal());
        Map<BlockPos, BlockState> want = new HashMap<>();
        for (var pl : bp.blocks()) want.put(origin.offset(AiBlueprintLibrary.rotateOffset(pl.offset(), Direction.NORTH)), pl.state());
        int wrong = 0;
        java.util.TreeSet<String> what = new java.util.TreeSet<>();
        for (var e : want.entrySet()) if (!h.getLevel().getBlockState(e.getKey()).is(e.getValue().getBlock())) {
            wrong++;
            what.add(e.getValue().getBlock() + " virou " + h.getLevel().getBlockState(e.getKey()).getBlock());
        }
        h.assertTrue(wrong == 0, bp.id() + ": " + wrong + " blocos faltando na obra " + what);
        }
        h.killAllEntities();
        h.succeed();
    }

    /** A fazenda de trigo do drone, com o jogo andando: o trigo fica de pe. */
    @GameTest(template = BOX, timeoutTicks = 300)
    public static void drone_fazendaDeTrigoFicaDePe(GameTestHelper h) {
        BlockPos dock = new BlockPos(1, 2, 1);
        h.setBlock(dock, ModBlocks.DRONE_DOCK.get());
        var be = (DroneDockBlockEntity) h.getBlockEntity(dock);
        // a caixa de testes nao recebe sol, e trigo no escuro cai (regra do jogo): luz por cima, no lugar do dia
        for (int x = 0; x < 20; x += 3) for (int z = 0; z < 20; z += 3) h.setBlock(new BlockPos(x, 7, z), Blocks.LIGHT);
        boolean[] started = {false};
        h.runAfterDelay(20, () -> started[0] = be.startJob("farm_trigo", h.absolutePos(new BlockPos(10, 2, 5)), Direction.NORTH, true));   // espera a luz se espalhar
        h.onEachTick(() -> { for (int k = 0; k < 10 && be.hasJob(); k++) PoderesTests.tick(h, be); });
        h.succeedWhen(() -> {
            int wheat = 0;
            for (int x = 0; x < 20; x++) for (int z = 0; z < 20; z++) if (h.getBlockState(new BlockPos(x, 3, z)).is(Blocks.WHEAT)) wheat++;
            h.assertTrue(started[0] && !be.hasJob() && wheat >= 45, "obra " + be.jobIndex() + "/" + be.jobTotal() + ", trigo: " + wheat + ", luz do ceu "
                    + h.getLevel().getBrightness(net.minecraft.world.level.LightLayer.SKY, h.absolutePos(new BlockPos(8, 3, 8))));
        });
    }

    @SuppressWarnings("unchecked")
    static Map<UUID, ServerPlayer> online(GameTestHelper h) {
        try {
            var f = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            f.setAccessible(true);
            return (Map<UUID, ServerPlayer>) f.get(h.getLevel().getServer().getPlayerList());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Transferencia: queda no meio nao troca o corpo nem gasta o chassi; dois jogadores nao dividem um chassi. */
    @GameTest(template = BOX)
    public static void transferenciaSobreviveAQueda(GameTestHelper h) {
        h.setBlock(P, ModBlocks.ADVANCED_SURGERY_STATION.get());
        var be = (AdvancedSurgeryStationBlockEntity) h.getBlockEntity(P);
        ServerPlayer a = PoderesTests.player(h, P.north(2)), b = PoderesTests.player(h, P.south(2));
        online(h).put(a.getUUID(), a);
        online(h).put(b.getUUID(), b);
        try {
            be.loadChassis("modtek:android_chassis");
            h.assertTrue(be.startTransfer(a.getUUID()) && !be.startTransfer(b.getUUID()), "dois na mesma maca");
            for (int k = 0; k < AdvancedSurgeryStationBlockEntity.TRANSFER_DURATION - 1; k++) PoderesTests.tick(h, be);
            be = (AdvancedSurgeryStationBlockEntity) restart(h, P);
            for (int k = 0; k < AdvancedSurgeryStationBlockEntity.TRANSFER_DURATION + 20; k++) PoderesTests.tick(h, be);
            h.assertTrue(be.hasChassis() && !PlayerBodyState.isSynthetic(a), "a queda no ultimo tick estragou a transferencia");
            h.assertTrue(be.startTransfer(a.getUUID()), "nao deixou tentar de novo");
            online(h).remove(a.getUUID());                                          // caiu a internet do jogador
            PoderesTests.tick(h, be);
            h.assertTrue(be.hasChassis() && !be.isTransferring(), "jogador saiu e a maca travou");
            online(h).put(a.getUUID(), a);
            be.startTransfer(a.getUUID());
            for (int k = 0; k < AdvancedSurgeryStationBlockEntity.TRANSFER_DURATION; k++) PoderesTests.tick(h, be);
            h.assertTrue(PlayerBodyState.isSynthetic(a) && !be.hasChassis() && !PlayerBodyState.isSynthetic(b), "a transferencia completa falhou");
            h.assertTrue(!be.startTransfer(b.getUUID()), "um chassi serviu para dois");
        } finally {
            online(h).remove(a.getUUID());
            online(h).remove(b.getUUID());
        }
        h.succeed();
    }

    /** Dois jogadores com a mesma maquina aberta, clicando um depois do outro: a soma dos itens nunca muda. */
    @GameTest(template = BOX)
    public static void doisJogadoresNaMesmaMaquina(GameTestHelper h) {
        List<String> bad = new ArrayList<>();
        for (Block block : machines()) {
            h.setBlock(P, block);
            BlockEntity be = h.getLevel().getBlockEntity(h.absolutePos(P));
            if (be instanceof MenuProvider mp) {
                ServerPlayer a = PoderesTests.player(h, P.north(2)), b = PoderesTests.player(h, P.south(2));
                AbstractContainerMenu ma = mp.createMenu(1, a.getInventory(), a), mb = mp.createMenu(2, b.getInventory(), b);
                if (ma != null && mb != null) {
                    int slot = 0;
                    for (Item i : ForgeRegistries.ITEMS) {                              // o que cada slot aceita
                        int own = ma.slots.size() - 36;
                        for (int s = 0; s < own && slot < 36; s++) if (ma.slots.get(s).mayPlace(new ItemStack(i))) {
                            a.getInventory().setItem(slot++, new ItemStack(i, Math.min(8, i.getMaxStackSize())));
                            break;
                        }
                    }
                    int before = total(a, b, ma);
                    for (int round = 0; round < 3; round++) for (int s = 0; s < ma.slots.size(); s++) {
                        ma.clicked(s, 0, ClickType.QUICK_MOVE, a);
                        mb.clicked(s, 0, ClickType.QUICK_MOVE, b);
                        mb.clicked(s, 0, ClickType.PICKUP, b);
                        ma.clicked(s, 1, ClickType.PICKUP, a);
                        mb.clicked(s, 0, ClickType.PICKUP, b);
                    }
                    int after = total(a, b, ma) + ma.getCarried().getCount() + mb.getCarried().getCount();
                    if (before != after) bad.add(ForgeRegistries.BLOCKS.getKey(block).getPath() + " " + before + " -> " + after);
                }
            }
            h.setBlock(P, Blocks.AIR);
        }
        h.killAllEntities();
        h.assertTrue(bad.isEmpty(), "conta mudou com dois jogadores: " + bad);
        h.succeed();
    }

    private static int total(ServerPlayer a, ServerPlayer b, AbstractContainerMenu m) {
        int n = 0;
        for (ServerPlayer p : new ServerPlayer[]{a, b}) for (ItemStack s : p.getInventory().items) n += s.getCount();
        for (int i = 0; i < m.slots.size() - 36; i++) n += m.slots.get(i).getItem().getCount();
        return n;
    }

    /** Senha da rede com dois jogadores: dono entra, estranho nao, 3 erros travam, senha nova expulsa, e tudo sobrevive ao reinicio. */
    @GameTest(template = BOX)
    public static void senhaDaRedeComDoisJogadores(GameTestHelper h) {
        var net = new ModNetworkSavedData();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        net.setOwner("d", 1, a);
        net.setPassword("d", 1, "segredo");
        h.assertTrue(net.canControl("d", 1, a) && !net.canControl("d", 1, b), "dono ou estranho errado");
        for (int i = 0; i < 3; i++) h.assertTrue(net.login("d", 1, b, "x", 100) == ModNetworkSavedData.Login.WRONG, "erro nao contou");
        h.assertTrue(net.login("d", 1, b, "segredo", 110) == ModNetworkSavedData.Login.WAIT, "nao travou depois de 3 erros");
        h.assertTrue(net.login("d", 1, b, "segredo", 800) == ModNetworkSavedData.Login.OK && net.canControl("d", 1, b), "senha certa recusada");
        CompoundTag saved = net.save(new CompoundTag());
        h.assertTrue(!saved.toString().contains("segredo"), "a senha esta escrita no save");
        net = ModNetworkSavedData.load(saved);
        h.assertTrue(net.canControl("d", 1, b) && net.isOwner("d", 1, a) && !net.isOwner("d", 1, b), "o reinicio perdeu dono ou convidado");
        net.setPassword("d", 1, "nova");
        h.assertTrue(!net.canControl("d", 1, b), "senha nova nao tirou o convidado");
        h.succeed();
    }
}

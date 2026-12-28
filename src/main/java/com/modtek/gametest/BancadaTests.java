package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.bench.AiCoreItem;
import com.modtek.ai.bench.BenchProject;
import com.modtek.ai.bench.BenchQuality;
import com.modtek.ai.bench.BenchStep;
import com.modtek.ai.bench.NeuralBenchBlockEntity;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModFluids;
import com.modtek.core.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Regras da Bancada Neural: ordem, material, energia, nota, devolucao, e o Nucleo dentro do Terminal. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BancadaTests {
    private static final String BOX = "caixa_teste";
    private static final BlockPos AT = new BlockPos(3, 2, 3);

    private BancadaTests() {}

    private static ServerPlayer someone(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "bancada")) {
            @Override public net.minecraft.world.phys.Vec3 position() { return h.absolutePos(AT.north()).getCenter(); }
        };
        p.getAbilities().instabuild = false;
        var v = h.absolutePos(AT.north()).getCenter();
        p.moveTo(v.x, v.y, v.z, 0, 0);
        return p;
    }

    private static NeuralBenchBlockEntity bench(GameTestHelper h, int fe) {
        h.setBlock(AT, ModBlocks.NEURAL_BENCH.get().defaultBlockState());
        NeuralBenchBlockEntity be = (NeuralBenchBlockEntity) h.getBlockEntity(AT);
        be.energy().setStored(fe);
        return be;
    }

    private static void stock(ServerPlayer p, BenchProject pr) {
        for (BenchStep s : pr.steps()) for (ItemStack n : pr.needs(s)) {
            check(!n.isEmpty(), "material que nao existe em " + s);
            p.getInventory().add(n.copy());
        }
        p.getInventory().add(new ItemStack(ModFluids.INDUSTRIAL_ACID_BUCKET.get()));
    }

    private static void check(boolean ok, String msg) { if (!ok) throw new net.minecraft.gametest.framework.GameTestAssertException(msg); }

    private static void play(GameTestHelper h, BenchProject pr, int score, java.util.function.BiConsumer<ServerPlayer, NeuralBenchBlockEntity> then) {
        ServerPlayer p = someone(h);
        NeuralBenchBlockEntity be = bench(h, 20_000);
        stock(p, pr);
        be.handle(p, NeuralBenchBlockEntity.OPEN, 0);
        be.handle(p, NeuralBenchBlockEntity.START, pr.ordinal());
        check(be.project() == pr && be.begun(), "nao comecou");
        for (int i = 0; i < pr.steps().length; i++) {
            int n = i;
            h.runAfterDelay(1 + i * 42L, () -> {
                check(be.step() == pr.steps()[n] && be.begun(), "etapa " + pr.steps()[n] + " nao comecou, esta em " + be.step());
                be.handle(p, NeuralBenchBlockEntity.DONE, 100);                              // cedo demais: tem que ignorar
                check(be.index() == n, "aceitou etapa pronta em 1 tick");
            });
            h.runAfterDelay(41 + i * 42L, () -> {
                be.handle(p, NeuralBenchBlockEntity.OPEN, 0);                                // o jogador falso nao esta na lista do mundo e perde a cadeira
                be.handle(p, NeuralBenchBlockEntity.DONE, score);
            });
        }
        h.runAfterDelay(4 + pr.steps().length * 42L, () -> {
            then.accept(p, be);
            h.succeed();
        });
    }

    @GameTest(template = BOX, timeoutTicks = 500)
    public static void nucleoFeitoAMaoAcordaOTerminal(GameTestHelper h) {
        play(h, BenchProject.CORE, 95, (p, be) -> {
            check(be.project() == null, "a mesa nao ficou vazia");
            ItemStack core = p.getInventory().items.stream().filter(s -> s.is(ModItems.AI_CORE.get())).findFirst().orElse(ItemStack.EMPTY);
            check(!core.isEmpty() && BenchQuality.of(core) == 3, "sem Nucleo perfeito");
            check(p.getInventory().countItem(Items.BUCKET) == 2, "os baldes nao voltaram");
            check(p.getInventory().countItem(Items.GOLD_INGOT) == 0, "o ouro nao foi gasto");
            check(be.stored() == 20_000 - 1_000 - 200 - 500 - 3_000, "energia errada: " + be.stored());
            BlockPos t = AT.above(3);
            h.setBlock(t, ModBlocks.AI_TERMINAL.get());
            AiTerminalBlockEntity ai = (AiTerminalBlockEntity) h.getBlockEntity(t);
            check(ai.takeCore().isEmpty(), "Terminal novo ja tinha mente");
            check(ai.installCore(core), "nao entrou");
            check(!ai.installCore(core), "entraram dois");
            var tag = ai.saveWithoutMetadata();
            check(tag.getInt("Trained") == 1 && tag.getInt("CoreQ") == 3, "a mente nao acordou na v1");
            tag.putInt("Trained", 3);
            ai.load(tag);
            h.getLevel().destroyBlock(h.absolutePos(t), false);
            var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(t)).inflate(3), e -> e.getItem().is(ModItems.AI_CORE.get()));
            check(drops.size() == 1 && drops.get(0).getItem().getTag().getInt(AiCoreItem.TRAINED) == 3 && BenchQuality.of(drops.get(0).getItem()) == 3, "quebrar o Terminal perdeu a mente");
        });
    }

    @GameTest(template = BOX, timeoutTicks = 400)
    public static void chipFeitoAMaoLevaANota(GameTestHelper h) {
        play(h, BenchProject.SENTINEL, 70, (p, be) -> {
            ItemStack chip = p.getInventory().items.stream().filter(s -> s.is(ModItems.CHIP_SENTINEL.get())).findFirst().orElse(ItemStack.EMPTY);
            check(BenchQuality.of(chip) == 2, "chip sem a nota certa: " + BenchQuality.of(chip));
            check(be.acid() == NeuralBenchBlockEntity.BATHS - 1, "o acido nao rendeu varios banhos");
        });
    }

    /** O inventario criativo le a descricao de todos os itens ao abrir: uma quebrada derruba o jogo. */
    @GameTest(template = BOX)
    public static void descricaoDeTodosOsItensAbre(GameTestHelper h) {
        StringBuilder bad = new StringBuilder();
        for (var item : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item);
            if (!id.getNamespace().equals(ModTek.MOD_ID)) continue;
            try {
                for (var c : new ItemStack(item).getTooltipLines(null, net.minecraft.world.item.TooltipFlag.NORMAL)) c.getString();
            } catch (LinkageError clientOnly) {
                // descricao que olha a tela do jogador: so existe no cliente, quem confere e a foto "criativo"
            } catch (RuntimeException e) {
                if (!String.valueOf(e.getMessage()).contains("invalid dist")) bad.append(id).append(' ').append(e).append("; ");
            }
        }
        check(bad.isEmpty(), "descricao quebrada: " + bad);
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 60)
    public static void fonteAtrasDaMestraDaEnergia(GameTestHelper h) {
        NeuralBenchBlockEntity be = bench(h, 0);
        h.setBlock(AT.south(), ModBlocks.CREATIVE_SOURCE.get());                              // a bancada do teste olha para o norte
        h.runAfterDelay(30, () -> {
            check(be.stored() > 10_000, "a fonte atras nao deu energia: " + be.stored());
            h.succeed();
        });
    }

    @GameTest(template = BOX)
    public static void bancadaRecusaEDevolve(GameTestHelper h) {
        ServerPlayer p = someone(h), other = someone(h);
        NeuralBenchBlockEntity be = bench(h, 20_000);
        be.handle(p, NeuralBenchBlockEntity.START, 0);
        check(be.project() == null, "comecou sem sentar na bancada");
        be.handle(p, NeuralBenchBlockEntity.OPEN, 0);
        be.handle(p, NeuralBenchBlockEntity.START, BenchProject.CORE.ordinal());
        check(be.project() == null, "comecou sem material");
        stock(p, BenchProject.CORE);
        be.energy().setStored(0);
        be.handle(p, NeuralBenchBlockEntity.START, BenchProject.CORE.ordinal());
        check(be.project() == null, "comecou sem energia");
        be.energy().setStored(20_000);
        int wafers = p.getInventory().countItem(BenchProject.CORE.needs(BenchStep.CUT).get(0).getItem());
        be.handle(p, NeuralBenchBlockEntity.START, BenchProject.CORE.ordinal());
        check(be.project() == BenchProject.CORE, "nao comecou");
        be.handle(other, NeuralBenchBlockEntity.SCRAP, 0);
        check(be.project() == BenchProject.CORE, "outra pessoa desmontou o trabalho");
        NeuralBenchBlockEntity copy = new NeuralBenchBlockEntity(be.getBlockPos(), be.getBlockState());
        copy.load(be.saveWithoutMetadata());
        check(copy.project() == BenchProject.CORE && copy.begun() && copy.refund().size() == 1, "nao guardou o trabalho");
        be.handle(p, NeuralBenchBlockEntity.SCRAP, 0);
        check(be.project() == null && p.getInventory().countItem(BenchProject.CORE.needs(BenchStep.CUT).get(0).getItem()) == wafers, "desmontar nao devolveu");
        be.handle(p, NeuralBenchBlockEntity.SCRAP, 0);
        check(p.getInventory().countItem(BenchProject.CORE.needs(BenchStep.CUT).get(0).getItem()) == wafers, "desmontar duas vezes duplicou");
        h.succeed();
    }
}

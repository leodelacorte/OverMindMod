package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.core.diary.Diary;
import com.modtek.core.item.EngineeringWrenchItem;
import com.modtek.core.machine.MultiblockPlans;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.machines.furnace.InductionFurnaceBlockEntity;
import com.modtek.machines.workbench.AssemblyRecipe;
import com.modtek.machines.workbench.WorkbenchMenu;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Diversao: Diario, montagem com um clique, Bancada em lote, copiar ajustes e o ritmo do comeco. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiversaoTests {
    private static final String BOX = "caixa_teste";
    private static final BlockPos AT = new BlockPos(6, 2, 4);

    private DiversaoTests() {}

    static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "alegre"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(6, 2, 1))));
        p.getInventory().clearContent();
        return p;
    }

    private static int count(ServerPlayer p, Item i) {
        return p.getInventory().countItem(i);
    }

    // ------------------------------------------------------------------ diario
    /** Um objetivo por vez, premio uma vez so, comemoracao unica e uma historia so ate o fim. */
    @GameTest(template = BOX)
    public static void diarioSegueAOrdemEPremiaUmaVez(GameTestHelper h) {
        ServerPlayer p = player(h);
        Diary.event(p, "ai");
        h.assertTrue(Diary.current(Diary.state(p)) == Diary.Step.ENERGY, "passar perto da IA de alguem pulou o comeco");
        for (Diary.Step s : Diary.Step.values()) {
            h.assertTrue(Diary.current(Diary.state(p)) == s, "ordem errada em " + s);
            h.assertTrue(!s.rewards().isEmpty() && s.needs().size() >= 2, "etapa com item que nao existe: " + s);
            p.getInventory().clearContent();
            h.assertTrue(!Diary.claim(p, s), "carimbo pago antes da hora em " + s);
            Diary.event(p, s.event);
            for (ItemStack r : s.rewards()) h.assertTrue(count(p, r.getItem()) == 0, "premio veio sem apertar o carimbo em " + s);
            h.assertTrue(Diary.waiting(Diary.state(p), s) && Diary.claim(p, s), "carimbo nao pagou em " + s);
            for (ItemStack r : s.rewards()) h.assertTrue(count(p, r.getItem()) == r.getCount(), "premio errado em " + s);
            h.assertTrue(!Diary.claim(p, s), "carimbo pagou duas vezes em " + s);
            for (ItemStack r : s.rewards()) h.assertTrue(count(p, r.getItem()) == r.getCount(), "premio dobrado em " + s);
        }
        h.assertTrue(Diary.current(Diary.state(p)) == null, "a historia nao acabou");
        h.succeed();
    }

    /** O Diario pede aco: basta ter no inventario. O progresso fica no NBT que passa pela morte. */
    @GameTest(template = BOX)
    public static void diarioVeOAcoESobreviveAMorte(GameTestHelper h) {
        ServerPlayer p = player(h);
        Diary.event(p, "generate");
        Diary.event(p, "melt");
        Diary.check(p);
        h.assertTrue(Diary.current(Diary.state(p)) == Diary.Step.STEEL, "fechou o aco sem aco");
        p.getInventory().add(new ItemStack(ModItems.CARBON_STEEL_INGOT.get()));
        Diary.check(p);
        h.assertTrue(Diary.current(Diary.state(p)) == Diary.Step.LATHE, "nao viu o aco");
        h.assertTrue(p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).contains("ModTekDiary"), "o progresso se perderia na morte");
        h.succeed();
    }

    // ------------------------------------------------------------------ sites
    /** Publicar poe no ar com o desenho escolhido; clicar de novo nao tira; endereco repetido ganha outro; os dados voltam inteiros. */
    @GameTest(template = BOX)
    public static void sitePublicaEContinuaNoAr(GameTestHelper h) {
        BlockPos other = AT.offset(-3, 0, 0);
        h.setBlock(AT, ModBlocks.AI_TERMINAL.get());
        h.setBlock(other, ModBlocks.AI_TERMINAL.get());
        var a = (com.modtek.ai.AiTerminalBlockEntity) h.getBlockEntity(AT);
        var b = (com.modtek.ai.AiTerminalBlockEntity) h.getBlockEntity(other);
        var net = com.modtek.ai.ModNetworkSavedData.get(h.getLevel().getServer());
        String domain = "teste" + UUID.randomUUID().toString().substring(0, 8) + ".tek";
        for (int t = 0; t < 3; t++) for (int c = 0; c < com.modtek.ai.AiSiteDesign.THEME_COLORS.length; c++) {
            var want = com.modtek.ai.AiSiteDesign.defaultFor("Minha IA").withTemplate(t).withTheme(c).withTexts(domain, "Site da Ana", "minha frase", "Entrar", "um texto");
            a.publishSite(want);
            a.publishSite(want);
            h.assertTrue(a.published(), "publicar de novo tirou o site do ar");
            h.assertTrue(a.site().equals(want), "o site mudou ao salvar: modelo " + t + ", cor " + c);
            h.assertTrue(com.modtek.ai.AiSiteDesign.load(a.site().save(), "x").equals(want), "o site nao volta igual do disco");
            long at = h.absolutePos(AT).asLong();
            h.assertTrue(net.all().stream().anyMatch(e -> e.pos() == at && want.equals(e.site())), "o Navegador nao recebeu o site");
        }
        b.publishSite(a.site());
        h.assertTrue(b.published() && !b.site().domain().equals(a.site().domain()), "dois sites com o mesmo endereco");
        a.onBroken();
        b.onBroken();
        h.succeed();
    }

    /** Rack, cabo e PC de verdade em volta do Terminal, com as pecas mais simples. Devolve o monitor. */
    public static BlockPos siteBase(net.minecraft.server.level.ServerLevel l, BlockPos term) {
        BlockPos up = term.above(), rack = up.south(), pc = up.east(2);
        l.setBlockAndUpdate(up, ModBlocks.NETWORK_CABLE.get().defaultBlockState());
        l.setBlockAndUpdate(up.east(), ModBlocks.NETWORK_CABLE.get().defaultBlockState());
        l.setBlockAndUpdate(rack, ModBlocks.DATACENTER_RACK.get().defaultBlockState());
        l.setBlockAndUpdate(pc, ModBlocks.PC_CASE_STANDARD.get().defaultBlockState());
        l.setBlockAndUpdate(pc.east(), ModBlocks.PC_MONITOR.get().defaultBlockState());
        var a = ((com.modtek.datacenter.DatacenterRackBlockEntity) l.getBlockEntity(rack)).items();
        var b = ((com.modtek.datacenter.PcCaseBlockEntity) l.getBlockEntity(pc)).items();
        simpleParts(List.of(a, b));
        siteEnergy(l, term);
        return pc.east();
    }

    /** Enche cada inventario com as pecas de computador mais simples que couberem. */
    public static void simpleParts(List<net.minecraftforge.items.ItemStackHandler> into) {
        var parts = java.util.EnumSet.of(com.modtek.datacenter.HardwarePart.MOTHERBOARD, com.modtek.datacenter.HardwarePart.CPU_TIER1, com.modtek.datacenter.HardwarePart.RAM_16GB,
                com.modtek.datacenter.HardwarePart.GPU_16GB, com.modtek.datacenter.HardwarePart.DRIVE_500GB, com.modtek.datacenter.HardwarePart.PC_CPU_COOLER, com.modtek.datacenter.HardwarePart.PC_PSU);
        for (Item item : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            var part = com.modtek.datacenter.HardwarePart.of(new ItemStack(item));
            if (part == null || !parts.contains(part)) continue;
            for (var inv : into) {
                ItemStack left = new ItemStack(item);
                for (int i = 0; i < inv.getSlots() && !left.isEmpty(); i++) left = inv.insertItem(i, left, false);
            }
        }
    }

    public static void siteEnergy(net.minecraft.server.level.ServerLevel l, BlockPos term) {
        for (BlockPos q : List.of(term.above().south(), term.above().east(2)))
            l.getBlockEntity(q).getCapability(ForgeCapabilities.ENERGY, null).ifPresent(e -> { for (int i = 0; i < 50; i++) e.receiveEnergy(1_000_000, false); });
    }

    /** O caminho inteiro: rack ligado, IA no ar, site publicado e aberto no PC; tirar do ar e mudar tambem chegam la. */
    @GameTest(template = BOX, timeoutTicks = 200)
    public static void siteAbreNoPcComIaLigada(GameTestHelper h) {
        h.setBlock(AT, ModBlocks.AI_TERMINAL.get());
        BlockPos term = h.absolutePos(AT), screen = siteBase(h.getLevel(), term);
        var ai = (com.modtek.ai.AiTerminalBlockEntity) h.getBlockEntity(AT);
        var tag = ai.saveWithoutMetadata();
        tag.putInt("Trained", 1);
        ai.load(tag);
        ServerPlayer p = player(h);
        ai.pressButton(0, p);
        String domain = "pc" + UUID.randomUUID().toString().substring(0, 8) + ".tek";
        var want = com.modtek.ai.AiSiteDesign.defaultFor("Minha IA").withTemplate(1).withTheme(6).withTexts(domain, "Site da Ana", "minha frase", "Entrar", "um texto");
        ai.publishSite(want);
        var pc = (com.modtek.datacenter.PcMonitorBlockEntity) h.getLevel().getBlockEntity(screen);
        h.runAfterDelay(60, () -> {
            var os = pc.buildState(h.getLevel());
            h.assertTrue(ai.isOnline(), "a IA nao ligou");
            h.assertTrue(os.status() == 0, "o PC nao achou a rede: " + os.status());
            h.assertTrue(os.sites().stream().anyMatch(x -> x.design().equals(want)), "o PC nao recebeu o site publicado");
            var second = want.withTheme(2);
            ai.publishSite(second);
            h.assertTrue(pc.buildState(h.getLevel()).sites().stream().anyMatch(x -> x.design().equals(second)), "a mudanca nao chegou ao PC");
            ai.onBroken();
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ montagem com um clique
    private static void oneClick(GameTestHelper h, Block controller) {
        h.setBlock(AT, controller);
        ServerPlayer p = player(h);
        BlockPos at = h.absolutePos(AT);
        List<MultiblockPlans.Cell> cells = MultiblockPlans.of(h.getLevel().getBlockState(at), at);
        h.assertTrue(cells.size() > 20, "planta vazia");
        MultiblockPlans.Result none = MultiblockPlans.assemble(p, at);
        int need = none.missing().values().stream().mapToInt(Integer::intValue).sum();
        h.assertTrue(none.placed() == 0 && need == cells.stream().filter(c -> c.want() != null).count(), "de maos vazias: colocou " + none.placed() + ", faltam " + need);
        // metade do material agora, metade depois; sobra 1 de cada para ver se gasta a conta certa
        none.missing().forEach((b, n) -> give(p, b, n / 2));
        MultiblockPlans.Result half = MultiblockPlans.assemble(p, at);
        h.assertTrue(half.placed() > 0 && !half.complete(), "nao usou o que tinha");
        half.missing().forEach((b, n) -> give(p, b, n + 1));
        MultiblockPlans.Result full = MultiblockPlans.assemble(p, at);
        h.assertTrue(full.complete() && half.placed() + full.placed() == need, "nao completou: " + full);
        half.missing().keySet().forEach(b -> h.assertTrue(count(p, b.asItem()) == 1, "gastou errado " + b + ": sobrou " + count(p, b.asItem())));
        h.runAfterDelay(50, () -> {
            var s = h.getLevel().getBlockState(at);
            for (var prop : s.getProperties()) if (prop.getName().equals("formed")) h.assertTrue(s.getValue(prop) == Boolean.TRUE, "montada e nao formou");
            h.assertTrue(MultiblockPlans.assemble(p, at).placed() == 0, "colocou bloco com a usina pronta");
            h.succeed();
        });
    }

    private static void give(ServerPlayer p, Block b, int n) {
        for (int left = n; left > 0; left -= 64) p.getInventory().add(new ItemStack(b, Math.min(64, left)));
    }

    @GameTest(template = BOX, timeoutTicks = 80) public static void umClique_cristalizacao(GameTestHelper h) { oneClick(h, ModBlocks.CRYSTALLIZER_CONTROLLER.get()); }
    @GameTest(template = BOX, timeoutTicks = 80) public static void umClique_reatorDeArco(GameTestHelper h) { oneClick(h, ModBlocks.ARC_REACTOR_CONTROLLER.get()); }
    @GameTest(template = BOX, timeoutTicks = 80) public static void umClique_supercritica(GameTestHelper h) { oneClick(h, ModBlocks.SUPERCRITICAL_CONTROLLER.get()); }
    @GameTest(template = BOX, timeoutTicks = 80) public static void umClique_eletroquimica(GameTestHelper h) { oneClick(h, ModBlocks.ELECTROCHEM_CONTROLLER.get()); }
    @GameTest(template = BOX, timeoutTicks = 80) public static void umClique_acelerador(GameTestHelper h) { oneClick(h, ModBlocks.ACCELERATOR_CONTROLLER.get()); }
    @GameTest(template = BOX, timeoutTicks = 80) public static void umClique_camaraCirurgica(GameTestHelper h) { oneClick(h, ModBlocks.SURGICAL_CHAMBER.get()); }

    /** Bloco do jogador no caminho fica em pe, e a base comum onde falta a porta e trocada e devolvida. */
    @GameTest(template = BOX)
    public static void umCliqueNaoDestroiNada(GameTestHelper h) {
        h.setBlock(AT, ModBlocks.CRYSTALLIZER_CONTROLLER.get());
        ServerPlayer p = player(h);
        BlockPos at = h.absolutePos(AT);
        var cells = MultiblockPlans.of(h.getLevel().getBlockState(at), at);
        BlockPos port = null, glass = null;
        for (var c : cells) {
            if (c.want() == ModBlocks.CRYSTALLIZER_ENERGY_PORT.get()) port = c.pos();
            if (c.want() == ModBlocks.CRYSTALLIZER_GLASS.get()) glass = c.pos();
        }
        h.getLevel().setBlock(port, ModBlocks.CRYSTALLIZER_BASE.get().defaultBlockState(), 3);
        h.getLevel().setBlock(glass, Blocks.CHEST.defaultBlockState(), 3);
        give(p, ModBlocks.CRYSTALLIZER_ENERGY_PORT.get(), 1);
        var r = MultiblockPlans.assemble(p, at);
        h.assertTrue(h.getLevel().getBlockState(glass).is(Blocks.CHEST) && glass.equals(r.blocked()), "mexeu no bau do jogador");
        h.assertTrue(h.getLevel().getBlockState(port).is(ModBlocks.CRYSTALLIZER_ENERGY_PORT.get()) && r.placed() >= 1, "nao trocou a base pela porta");
        h.succeed();
    }

    // ------------------------------------------------------------------ bancada
    private static AssemblyRecipe arm(GameTestHelper h) {
        for (AssemblyRecipe r : h.getLevel().getRecipeManager().getAllRecipesFor(com.modtek.core.ModRecipes.ASSEMBLY_TYPE.get()))
            if (r.getResultItem(h.getLevel().registryAccess()).is(ModItems.MECHANICAL_ARM.get())) return r;
        throw new IllegalStateException("sem receita do braco");
    }

    /** Enche a grade, devolve ao trocar, monta em lote gastando a conta certa e para quando o inventario enche. */
    @GameTest(template = BOX)
    public static void bancadaEncheEMontaEmLote(GameTestHelper h) {
        h.setBlock(AT, ModBlocks.ENGINEERING_WORKBENCH.get());
        ServerPlayer p = player(h);
        AssemblyRecipe r = arm(h);
        for (var in : r.getIngredients()) if (!in.isEmpty()) p.getInventory().add(in.getItems()[0].copyWithCount(5));
        int before = total(p), parts = (int) r.getIngredients().stream().filter(i -> !i.isEmpty()).count();
        WorkbenchMenu m = new WorkbenchMenu(1, p.getInventory(), h.absolutePos(AT));
        h.assertTrue(WorkbenchMenu.possible(r, p.getInventory(), 64) == 5, "contou " + WorkbenchMenu.possible(r, p.getInventory(), 64));
        m.request(r.getId(), 0);
        h.assertTrue(m.getSlot(0).getItem().is(ModItems.MECHANICAL_ARM.get()), "a grade nao montou o braco");
        h.assertTrue(total(p) == before - parts, "tirou " + (before - total(p)) + " itens em vez de " + parts);
        m.request(r.getId(), 3);
        h.assertTrue(count(p, ModItems.MECHANICAL_ARM.get()) == 3 && total(p) == before - parts * 3 + 3, "lote de 3 errado: " + total(p) + " de " + before);
        for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).isEmpty()) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        int full = total(p);
        m.request(r.getId(), 64);
        h.assertTrue(count(p, ModItems.MECHANICAL_ARM.get()) >= 3 && total(p) == full - (parts - 1) * (count(p, ModItems.MECHANICAL_ARM.get()) - 3), "perdeu item com o inventario cheio");
        m.removed(p);
        h.succeed();
    }

    private static int total(ServerPlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    // ------------------------------------------------------------------ chave
    @GameTest(template = BOX)
    public static void chaveCopiaEColaAjustes(GameTestHelper h) {
        BlockPos b = AT.east(3), c = AT.east(5);
        h.setBlock(AT, ModBlocks.MECHANICAL_DRILL.get());
        h.setBlock(b, ModBlocks.MECHANICAL_DRILL.get());
        h.setBlock(c, ModBlocks.CNC_LATHE.get());
        UtilityMachine from = (UtilityMachine) h.getBlockEntity(AT), to = (UtilityMachine) h.getBlockEntity(b);
        from.press(12);
        from.press(12);
        from.press(1);
        from.energy().setStored(5_000);
        ServerPlayer p = player(h);
        ItemStack w = new ItemStack(ModItems.ENGINEERING_WRENCH.get());
        h.assertTrue(!EngineeringWrenchItem.config(p, w, h.absolutePos(b)), "colou sem ter copiado");
        p.setShiftKeyDown(true);
        h.assertTrue(EngineeringWrenchItem.config(p, w, h.absolutePos(AT)), "nao copiou");
        p.setShiftKeyDown(false);
        EngineeringWrenchItem.config(p, w, h.absolutePos(b));
        CompoundTag x = from.copyConfig(), y = to.copyConfig();
        h.assertTrue(x.equals(y) && to.mode() == from.mode() && from.mode() == 1, "ajustes diferentes: " + x + " / " + y);
        h.assertTrue(to.energy().getEnergyStored() == 0, "copiou energia");
        CompoundTag lathe = ((com.modtek.core.machine.Configurable) h.getBlockEntity(c)).copyConfig();
        EngineeringWrenchItem.config(p, w, h.absolutePos(c));
        h.assertTrue(lathe.equals(((com.modtek.core.machine.Configurable) h.getBlockEntity(c)).copyConfig()), "a broca mexeu no torno");
        h.succeed();
    }

    // ------------------------------------------------------------------ ritmo do comeco
    /**
     * Quanto o jogador espera pela energia ate o primeiro Braco Mecanico, com 1 e 2 Peltiers do comeco (37 FE/t cada):
     * 2 fornadas de latao e 5 de aco, mais 4 pecas no Torno. Meta: 30 min no total, com no maximo 12 esperando.
     */
    @GameTest(template = BOX)
    public static void primeiroBracoEmMenosDeMeiaHora(GameTestHelper h) {
        double one = wait(h, 37), two = wait(h, 74);
        ModTek.LOGGER.info("[RITMO] espera por energia ate o primeiro braco: 1 Peltier {} min, 2 Peltiers {} min", one, two);
        h.assertTrue(two <= 8 && one <= 16, "espera longa demais: 1 Peltier " + one + " min, 2 Peltiers " + two + " min");
        h.succeed();
    }

    private static double wait(GameTestHelper h, int fe) {
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, ModBlocks.INDUCTION_FURNACE.get());
        InductionFurnaceBlockEntity f = (InductionFurnaceBlockEntity) h.getBlockEntity(AT);
        f.items().setStackInSlot(InductionFurnaceBlockEntity.SLOT_MOLD, new ItemStack(ModItems.INGOT_MOLD.get()));
        int ticks = melt(h, f, fe, new ItemStack(Items.COPPER_INGOT, 4), new ItemStack(ModItems.ZINC_INGOT.get(), 2), 6);
        ticks += melt(h, f, fe, new ItemStack(Items.IRON_INGOT, 10), new ItemStack(Items.CHARCOAL, 5), 10);
        ticks += 4 * 6 * 20 * Math.max(1, 64 / fe);                                  // 4 pecas de 6 s no Torno
        return Math.round(ticks / 120.0) / 10.0;
    }

    private static int melt(GameTestHelper h, InductionFurnaceBlockEntity f, int fe, ItemStack a, ItemStack b, int want) {
        f.items().setStackInSlot(InductionFurnaceBlockEntity.SLOT_OUT, ItemStack.EMPTY);
        f.items().setStackInSlot(InductionFurnaceBlockEntity.SLOT_A, a);
        f.items().setStackInSlot(InductionFurnaceBlockEntity.SLOT_B, b);
        try {
            var tick = InductionFurnaceBlockEntity.class.getDeclaredMethod("serverTick", net.minecraft.world.level.Level.class);
            tick.setAccessible(true);
            var in = f.getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(IllegalStateException::new);
            for (int t = 1; t < 60_000; t++) {
                in.receiveEnergy(fe, false);
                tick.invoke(f, h.getLevel());
                if (f.items().getStackInSlot(InductionFurnaceBlockEntity.SLOT_OUT).getCount() >= want) return t;
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException("o forno nunca terminou com " + fe + " FE/t");
    }
}

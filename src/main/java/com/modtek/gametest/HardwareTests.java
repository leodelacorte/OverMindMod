package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.hardware.HwBenchBlockEntity;
import com.modtek.hardware.HwProject;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Bancada de Hardware: todo componente tem receita, e montar gasta o material e entrega a peca. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HardwareTests {
    private static final String BOX = "caixa_teste";

    private HardwareTests() {}

    @GameTest(template = BOX, timeoutTicks = 400)
    public static void bancadaMontaComponente(GameTestHelper h) {
        for (HwProject p : HwProject.values()) h.assertTrue(!p.needs(h.getLevel()).isEmpty() && !p.result().isEmpty(), "sem receita: " + p);
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, ModBlocks.HW_BENCH.get());
        HwBenchBlockEntity bench = (HwBenchBlockEntity) h.getBlockEntity(at);
        bench.charge(1000);
        bench.charge(1000);
        Player p = h.makeMockPlayer();
        BlockPos abs = h.absolutePos(at);
        p.setPos(abs.getX() + .5, abs.getY() + 1, abs.getZ() + .5);
        HwProject cpu = HwProject.CPU_TIER1;
        for (Ingredient in : cpu.needs(h.getLevel())) p.getInventory().add(new ItemStack(in.getItems()[0].getItem()));
        bench.handle(p, HwBenchBlockEntity.START, cpu.ordinal());
        h.assertTrue(bench.project() == cpu && p.getInventory().items.stream().allMatch(ItemStack::isEmpty), "nao comecou ou nao gastou");
        for (int i = 0; i < cpu.steps.length; i++) h.runAfterDelay(25L * (i + 1), () -> bench.handle(p, HwBenchBlockEntity.DONE, 70));
        h.runAfterDelay(120, () -> {
            h.assertTrue(bench.project() == null && p.getInventory().countItem(cpu.item()) == 1, "nao entregou: etapa " + bench.index());
            h.succeed();
        });
    }
}

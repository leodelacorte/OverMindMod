package com.modtek.simulation;

import com.modtek.machines.PairPart;
import com.modtek.machines.TallPart;
import com.modtek.machines.furnace.InductionFurnaceBlock;
import com.modtek.machines.wind.WindTurbineBlock;
import com.modtek.machines.workbench.EngineeringWorkbenchBlock;
import com.modtek.machines.workbench.WorkbenchPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

import javax.annotation.Nullable;
import java.util.List;

/** Regras de obra comuns a lista de materiais e ao construtor: custo de cada bloco, blocos de varias partes, rotacao. */
public final class BuildParts {
    private BuildParts() {}

    /**
     * Deslocamento das outras partes de um bloco que ocupa mais de uma casa (cama, porta, forno 1x2, turbina 1x3).
     * Lista vazia = bloco comum; null = parte secundaria (e posta e paga junto com a principal, a que dropa o item).
     */
    @Nullable
    public static List<BlockPos> partners(BlockState s) {
        if (s.getBlock() instanceof com.modtek.core.MultiCellBlock m)
            return m.isMaster(s) ? m.cells(s, BlockPos.ZERO).keySet().stream().filter(p -> !p.equals(BlockPos.ZERO)).toList() : null;
        if (s.hasProperty(BlockStateProperties.BED_PART)) {
            if (s.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT) return null;
            return List.of(BlockPos.ZERO.relative(s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite()));
        }
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? null : List.of(BlockPos.ZERO.above());
        }
        if (s.hasProperty(InductionFurnaceBlock.PART)) {
            return s.getValue(InductionFurnaceBlock.PART) == PairPart.RIGHT ? null : pair(s);
        }
        if (s.hasProperty(EngineeringWorkbenchBlock.PART)) {
            return s.getValue(EngineeringWorkbenchBlock.PART) == WorkbenchPart.RIGHT ? null : pair(s);
        }
        if (s.hasProperty(WindTurbineBlock.PART)) {
            return s.getValue(WindTurbineBlock.PART) != TallPart.BOTTOM ? null : List.of(BlockPos.ZERO.above(), BlockPos.ZERO.above(2));
        }
        return List.of();
    }

    private static List<BlockPos> pair(BlockState s) {
        return List.of(BlockPos.ZERO.relative(s.getValue(BlockStateProperties.HORIZONTAL_FACING).getCounterClockWise()));
    }

    /** Item (e quantidade) que o bloco custa; vazio = parte secundaria ou bloco que nao existe como item. */
    public static ItemStack cost(BlockState s) {
        if (partners(s) == null) return ItemStack.EMPTY;
        if (s.is(Blocks.WATER)) return new ItemStack(Items.WATER_BUCKET);
        if (s.is(Blocks.LAVA)) return new ItemStack(Items.LAVA_BUCKET);
        if (s.is(Blocks.FARMLAND) || s.is(Blocks.DIRT_PATH)) return new ItemStack(Items.DIRT);
        Item it = s.getBlock().asItem();
        if (it == Items.AIR) return ItemStack.EMPTY;
        boolean two = s.hasProperty(BlockStateProperties.SLAB_TYPE) && s.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE;
        return new ItemStack(it, two ? 2 : 1);
    }

    /** Gira o estado; blocos que tem frente mas nao implementam rotate() sao girados pela propriedade. */
    @SuppressWarnings("deprecation")
    public static BlockState rotate(BlockState s, Rotation r) {
        BlockState out = s.rotate(r);
        if (r == Rotation.NONE || out != s) return out;
        if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            Direction d = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return s.setValue(BlockStateProperties.HORIZONTAL_FACING, r.rotate(d));
        }
        if (s.hasProperty(BlockStateProperties.FACING)) {
            return s.setValue(BlockStateProperties.FACING, r.rotate(s.getValue(BlockStateProperties.FACING)));
        }
        return out;
    }
}

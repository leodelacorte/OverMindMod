package com.modtek.core.machine;

import com.modtek.core.ModBlocks;
import com.modtek.surgery.SurgicalStructure;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Montagem com um clique: o terminal de uma usina coloca os blocos que voce tem no inventario, nos mesmos lugares do
 * holograma (portas incluidas), e diz quantos de cada ainda faltam.
 */
public final class MultiblockPlans {
    /** want null = tem que ficar vazio; base = bloco comum que pode estar no lugar da porta. */
    public record Cell(BlockPos pos, @Nullable Block want, @Nullable Block base) {}

    /** missing = bloco -> quantos faltam; blocked = primeiro lugar ocupado por outra coisa. */
    public record Result(int placed, Map<Block, Integer> missing, @Nullable BlockPos blocked) {
        public boolean complete() { return missing.isEmpty() && blocked == null; }
    }

    private interface Layout { @Nullable Block at(int a, int b, int y); }

    private MultiblockPlans() {}

    /** Todas as casas, de baixo para cima, ou vazio se este bloco nao comanda nada. */
    public static List<Cell> of(BlockState s, BlockPos pos) {
        List<Cell> out = new ArrayList<>();
        if (!s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return out;
        Direction facing = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (s.is(ModBlocks.CRYSTALLIZER_CONTROLLER.get())) {
            box(out, pos, facing, 1, 1, 6, ModBlocks.CRYSTALLIZER_BASE.get(), (a, b, y) -> y == 0
                    ? a == -1 && b == 0 ? ModBlocks.CRYSTALLIZER_FLUID_IN.get() : a == 1 && b == 0 ? ModBlocks.CRYSTALLIZER_ITEM_OUT.get()
                    : a == 0 && b == 1 ? ModBlocks.CRYSTALLIZER_ENERGY_PORT.get() : ModBlocks.CRYSTALLIZER_BASE.get()
                    : y == 5 ? a == 0 && b == 0 ? ModBlocks.CRYSTALLIZER_THERMAL_CORE.get() : ModBlocks.CRYSTALLIZER_TOP_CAP.get()
                    : a == 0 && b == 0 ? null : ModBlocks.CRYSTALLIZER_GLASS.get());
        } else if (s.is(ModBlocks.ARC_REACTOR_CONTROLLER.get())) {
            box(out, pos, facing, 1, 1, 5, ModBlocks.ARC_REACTOR_BASE.get(), (a, b, y) -> y == 0
                    ? a == -1 && b == 0 ? ModBlocks.ARC_REACTOR_GAS_PORT.get() : a == 1 && b == 0 ? ModBlocks.ARC_REACTOR_ENERGY_PORT.get()
                    : a == 0 && b == 1 ? ModBlocks.ARC_REACTOR_COOLANT_PORT.get() : ModBlocks.ARC_REACTOR_BASE.get()
                    : y == 4 ? ModBlocks.ARC_REACTOR_COOLING_CAP.get() : a != 0 || b != 0 ? ModBlocks.ARC_REACTOR_GLASS.get()
                    : y == 2 ? null : ModBlocks.ARC_REACTOR_ELECTRODE.get());
        } else if (s.is(ModBlocks.SUPERCRITICAL_CONTROLLER.get())) {
            box(out, pos, facing, 1, 1, 5, ModBlocks.SUPERCRITICAL_COMPRESSOR_BASE.get(), (a, b, y) -> y == 0
                    ? a == -1 && b == 0 ? ModBlocks.SUPERCRITICAL_FLUID_PORT.get() : a == 1 && b == 0 ? ModBlocks.SUPERCRITICAL_ENERGY_PORT.get()
                    : ModBlocks.SUPERCRITICAL_COMPRESSOR_BASE.get()
                    : y == 4 ? ModBlocks.SUPERCRITICAL_RADIATOR.get() : a != 0 || b != 0 ? ModBlocks.SUPERCRITICAL_REINFORCED_GLASS.get()
                    : y == 2 ? ModBlocks.SUPERCRITICAL_ROTOR_CORE.get() : null);
        } else if (s.is(ModBlocks.ELECTROCHEM_CONTROLLER.get())) {
            box(out, pos, facing, 2, 1, 4, ModBlocks.ELECTROCHEM_TANK_BASE.get(), (a, b, y) -> {
                boolean inner = b == 0 && Math.abs(a) <= 1;
                if (y == 0) return a == -1 && b == -1 ? ModBlocks.ELECTROCHEM_FLUID_IN.get() : a == 1 && b == -1 ? ModBlocks.ELECTROCHEM_FLUID_OUT.get()
                        : a == 0 && b == 1 ? ModBlocks.ELECTROCHEM_ENERGY_PORT.get() : ModBlocks.ELECTROCHEM_TANK_BASE.get();
                if (y == 3) return inner ? ModBlocks.ELECTROCHEM_ELECTRODE_RACK.get() : a == 0 && b == -1 ? ModBlocks.ELECTROCHEM_PLATE_FEEDER.get() : ModBlocks.ELECTROCHEM_EXHAUST.get();
                return inner ? null : ModBlocks.ELECTROCHEM_GLASS.get();
            });
        } else if (s.is(ModBlocks.ACCELERATOR_CONTROLLER.get())) {
            Direction back = facing.getOpposite();
            BlockPos center = pos.relative(back, 3);
            for (int y = 0; y <= 2; y++) for (int a = -3; a <= 3; a++) for (int d = -3; d <= 3; d++) {
                if (Math.abs(a) != 3 && Math.abs(d) != 3) continue;
                Block want = Math.abs(a) == 3 && Math.abs(d) == 3 ? ModBlocks.ACCELERATOR_SUPERMAGNET.get()
                        : y == 1 ? a == 0 && d == 3 ? ModBlocks.ACCELERATOR_COLLISION_CHAMBER.get() : ModBlocks.ACCELERATOR_BEAM_GLASS.get()
                        : y == 2 ? ModBlocks.ACCELERATOR_CASING.get()
                        : a == -1 && d == -3 ? ModBlocks.ACCELERATOR_ENERGY_IN.get() : a == 1 && d == -3 ? ModBlocks.ACCELERATOR_ENERGY_OUT.get()
                        : a == -3 && d == 0 ? ModBlocks.ACCELERATOR_COOLANT_PORT.get() : a == 3 && d == 0 ? ModBlocks.ACCELERATOR_ITEM_PORT.get() : ModBlocks.ACCELERATOR_CASING.get();
                add(out, pos, center.relative(back, d).relative(back.getClockWise(), a).above(y), want, ModBlocks.ACCELERATOR_CASING.get());
            }
        } else if (s.is(ModBlocks.SURGICAL_CHAMBER.get())) {
            SurgicalStructure.forEach(pos, facing, (p, want) -> out.add(new Cell(p, want, null)));
        }
        return out;
    }

    /** A estrutura inteira em forma de simulacao 3D (canto em 0,0,0), ou null se este bloco nao comanda nada. */
    @Nullable
    public static com.modtek.simulation.Simulation simulation(Block controller) {
        List<Cell> cells = of(controller.defaultBlockState(), BlockPos.ZERO);
        if (cells.isEmpty()) return null;
        int x0 = 0, y0 = 0, z0 = 0, x1 = 0, y1 = 0, z1 = 0;
        for (Cell c : cells) {
            x0 = Math.min(x0, c.pos.getX());
            y0 = Math.min(y0, c.pos.getY());
            z0 = Math.min(z0, c.pos.getZ());
            x1 = Math.max(x1, c.pos.getX());
            y1 = Math.max(y1, c.pos.getY());
            z1 = Math.max(z1, c.pos.getZ());
        }
        BlockPos corner = new BlockPos(x0, y0, z0);
        List<BlockState> palette = new ArrayList<>(List.of(controller.defaultBlockState()));
        List<com.modtek.simulation.Simulation.Block> blocks = new ArrayList<>(List.of(new com.modtek.simulation.Simulation.Block(BlockPos.ZERO.subtract(corner), 0)));
        for (Cell c : cells) {
            if (c.want == null) continue;
            BlockState s = c.want.defaultBlockState();
            if (!palette.contains(s)) palette.add(s);
            blocks.add(new com.modtek.simulation.Simulation.Block(c.pos.subtract(corner), palette.indexOf(s)));
        }
        String id = "plano/" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(controller).getPath();
        return new com.modtek.simulation.Simulation(id, "", id, "", List.of(), List.of(), new net.minecraft.core.Vec3i(x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1), palette, blocks);
    }

    private static void box(List<Cell> out, BlockPos pos, Direction facing, int halfA, int halfB, int height, Block base, Layout l) {
        Direction back = facing.getOpposite();
        BlockPos center = pos.relative(back);
        for (int y = 0; y < height; y++) for (int a = -halfA; a <= halfA; a++) for (int b = -halfB; b <= halfB; b++)
            add(out, pos, center.relative(back, b).relative(back.getClockWise(), a).above(y), l.at(a, b, y), base);
    }

    private static void add(List<Cell> out, BlockPos origin, BlockPos p, @Nullable Block want, Block base) {
        if (!p.equals(origin)) out.add(new Cell(p, want, want == null || want == base ? null : base));
    }

    /** Portas e alimentador podem estar em outra casa do anel: so as pecas que tambem aceitam a base contam assim. */
    private static boolean isPort(Block b) {
        return PORTS.contains(b);
    }

    private static final Set<Block> PORTS = Set.of(ModBlocks.CRYSTALLIZER_FLUID_IN.get(), ModBlocks.CRYSTALLIZER_ITEM_OUT.get(), ModBlocks.CRYSTALLIZER_ENERGY_PORT.get(),
            ModBlocks.ARC_REACTOR_GAS_PORT.get(), ModBlocks.ARC_REACTOR_ENERGY_PORT.get(), ModBlocks.ARC_REACTOR_COOLANT_PORT.get(),
            ModBlocks.SUPERCRITICAL_FLUID_PORT.get(), ModBlocks.SUPERCRITICAL_ENERGY_PORT.get(),
            ModBlocks.ELECTROCHEM_FLUID_IN.get(), ModBlocks.ELECTROCHEM_FLUID_OUT.get(), ModBlocks.ELECTROCHEM_ENERGY_PORT.get(), ModBlocks.ELECTROCHEM_PLATE_FEEDER.get(),
            ModBlocks.ACCELERATOR_ENERGY_IN.get(), ModBlocks.ACCELERATOR_ENERGY_OUT.get(), ModBlocks.ACCELERATOR_COOLANT_PORT.get(), ModBlocks.ACCELERATOR_ITEM_PORT.get());

    public static Result assemble(ServerPlayer player, BlockPos controller) {
        ServerLevel level = player.serverLevel();
        List<Cell> cells = of(level.getBlockState(controller), controller);
        Map<Block, Integer> missing = new LinkedHashMap<>();
        Set<Block> portsThere = new java.util.HashSet<>();
        for (Cell c : cells) {
            Block b = level.getBlockState(c.pos).getBlock();
            if (isPort(b)) portsThere.add(b);
        }
        BlockPos blocked = null;
        int placed = 0;
        boolean free = player.getAbilities().instabuild;
        for (Cell c : cells) {
            BlockState now = level.getBlockState(c.pos);
            Block want = c.want;
            if (want == null) {
                if (!now.isAir() && blocked == null) blocked = c.pos;
                continue;
            }
            if (now.is(want)) continue;
            boolean port = isPort(want);
            if (port && portsThere.contains(want)) want = plain(want, c.base);        // a porta ja esta em outra casa: aqui vai o bloco comum
            Block here = now.getBlock();
            if (here == want || isPort(here) && (c.base != null || cellTakesPorts(c, cells))) continue;
            boolean swap = port && want == c.want && c.base != null && here == plain(want, c.base);     // bloco comum onde falta a porta: troca
            if (!swap && !now.canBeReplaced()) {
                if (blocked == null) blocked = c.pos;
                continue;
            }
            if (!player.mayBuild() || !Protection.canPlace(level, c.pos, player.getUUID()) || !free && !take(player.getInventory(), want)) {
                missing.merge(want, 1, Integer::sum);
                continue;
            }
            if (swap && !free) player.getInventory().placeItemBackInInventory(new ItemStack(here));
            level.setBlock(c.pos, want.defaultBlockState(), Block.UPDATE_ALL);
            if (port) portsThere.add(want);
            placed++;
        }
        if (placed > 0) {
            var sound = level.getBlockState(controller).getSoundType();
            level.playSound(null, controller, sound.getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS, 1f, 0.9f);
        }
        return new Result(placed, missing, blocked);
    }

    /** O bloco comum no lugar da porta: a base, menos o alimentador da Eletroquimica, que troca com o exaustor. */
    private static Block plain(Block port, @Nullable Block base) {
        return port == ModBlocks.ELECTROCHEM_PLATE_FEEDER.get() ? ModBlocks.ELECTROCHEM_EXHAUST.get() : base;
    }

    /** Casa de bloco comum que ja recebeu uma porta do jogador (as portas podem ficar em qualquer casa do anel). */
    private static boolean cellTakesPorts(Cell c, List<Cell> cells) {
        for (Cell o : cells) if (o.pos.getY() == c.pos.getY() && o.want != null && isPort(o.want) && plain(o.want, o.base) == c.want) return true;
        return false;
    }

    private static boolean take(Inventory inv, Block block) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(block.asItem())) {
                inv.removeItem(i, 1);
                return true;
            }
        }
        return false;
    }

    /** Clique no terminal: monta o que der e escreve no chat o que falta, com a quantidade de cada bloco. */
    public static void use(ServerPlayer player, BlockPos controller) {
        Result r = assemble(player, controller);
        if (r.placed > 0) player.displayClientMessage(Component.translatable("message.modtek.assemble.placed", r.placed).withStyle(ChatFormatting.AQUA), false);
        if (!r.missing.isEmpty()) {
            MutableComponent list = Component.empty();
            r.missing.forEach((b, n) -> {
                if (!list.getSiblings().isEmpty()) list.append(", ");
                list.append(n + "x ").append(b.getName());
            });
            player.displayClientMessage(Component.translatable("message.modtek.assemble.missing", list).withStyle(ChatFormatting.GOLD), false);
        }
        if (r.blocked != null) player.displayClientMessage(Component.translatable("message.modtek.assemble.blocked",
                r.blocked.getX(), r.blocked.getY(), r.blocked.getZ()).withStyle(ChatFormatting.RED), false);
    }
}

package com.modtek.ai.builder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.modtek.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Biblioteca 100% offline e procedural de Blueprints de casas, galpoes e farms automaticas
 * construidas bloco a bloco pelo Drone Construtor da IA.
 */
public final class AiBlueprintLibrary {
    public record Placement(BlockPos offset, BlockState state) {}

    public record Blueprint(String id, int minAiVersion, String sizeLabel, List<Placement> blocks) {
        public net.minecraft.network.chat.Component displayName() { return net.minecraft.network.chat.Component.translatable("ai.modtek.bp." + id); }

        public Map<Item, Integer> materials() {
            Map<Item, Integer> counts = new HashMap<>();
            for (Placement p : blocks) {
                if (p.state().isAir() || p.state().liquid()) continue;
                Item item = p.state().getBlock().asItem();
                if (item != Items.AIR) counts.merge(item, 1, Integer::sum);
            }
            return counts;
        }
    }

    private static final List<Blueprint> ALL = new ArrayList<>();

    private AiBlueprintLibrary() {}

    public static List<Blueprint> all() {
        ensureInit();
        return ALL;
    }

    public static Blueprint byId(String id) {
        ensureInit();
        if (id == null) return null;
        String key = id.toLowerCase(Locale.ROOT).trim();
        for (Blueprint b : ALL) {
            if (b.id().equals(key)) return b;
        }
        return null;
    }

    public static BlockPos rotateOffset(BlockPos off, Direction facing) {
        return switch (facing) {
            case SOUTH -> new BlockPos(-off.getX(), off.getY(), -off.getZ());
            case EAST -> new BlockPos(off.getZ(), off.getY(), -off.getX());
            case WEST -> new BlockPos(-off.getZ(), off.getY(), off.getX());
            default -> off;
        };
    }

    public static BlockState rotateState(BlockState st, Direction facing) {
        if (st.hasProperty(HorizontalDirectionalBlock.FACING)) {
            Direction orig = st.getValue(HorizontalDirectionalBlock.FACING);
            Direction rot = switch (facing) {
                case SOUTH -> orig.getOpposite();
                case EAST -> orig.getClockWise();
                case WEST -> orig.getCounterClockWise();
                default -> orig;
            };
            return st.setValue(HorizontalDirectionalBlock.FACING, rot);
        }
        if (st.hasProperty(ChestBlock.FACING)) {
            Direction orig = st.getValue(ChestBlock.FACING);
            Direction rot = switch (facing) {
                case SOUTH -> orig.getOpposite();
                case EAST -> orig.getClockWise();
                case WEST -> orig.getCounterClockWise();
                default -> orig;
            };
            return st.setValue(ChestBlock.FACING, rot);
        }
        if (st.hasProperty(net.minecraft.world.level.block.DirectionalBlock.FACING)) {
            Direction orig = st.getValue(net.minecraft.world.level.block.DirectionalBlock.FACING);
            if (orig.getAxis().isHorizontal()) {
                Direction rot = switch (facing) {
                    case SOUTH -> orig.getOpposite();
                    case EAST -> orig.getClockWise();
                    case WEST -> orig.getCounterClockWise();
                    default -> orig;
                };
                return st.setValue(net.minecraft.world.level.block.DirectionalBlock.FACING, rot);
            }
        }
        return st;
    }

    private static void ensureInit() {
        if (!ALL.isEmpty()) return;
        ALL.add(buildModernHouse());
        ALL.add(buildWoodCabin());
        ALL.add(buildFactoryHall());
        ALL.add(buildAntennaTower());
        ALL.add(buildWheatFarm());
        ALL.add(buildWoodFarm());
        ALL.add(buildStoneFarm());
    }

    private static void put(List<Placement> list, int x, int y, int z, Block b) {
        put(list, x, y, z, b.defaultBlockState());
    }

    /** Um bloco por lugar: o ultimo vale. Dois no mesmo lugar travavam a obra (o drone nao apaga bloco pronto). */
    private static void put(List<Placement> list, int x, int y, int z, BlockState st) {
        BlockPos at = new BlockPos(x, y, z);
        list.removeIf(q -> q.offset().equals(at));
        list.add(new Placement(at, st));
    }

    private static Blueprint buildModernHouse() {
        List<Placement> p = new ArrayList<>();
        // 9x6x9 white concrete & gray slate modern tech house
        for (int x = -4; x <= 4; x++) {
            for (int z = 0; z <= 8; z++) {
                put(p, x, 0, z, (x == -4 || x == 4 || z == 0 || z == 8) ? Blocks.GRAY_CONCRETE : Blocks.SMOOTH_QUARTZ);
            }
        }
        for (int y = 1; y <= 4; y++) {
            for (int x = -4; x <= 4; x++) {
                for (int z = 0; z <= 8; z++) {
                    boolean edge = x == -4 || x == 4 || z == 0 || z == 8;
                    if (!edge) continue;
                    // Front doorway opening
                    if (z == 0 && (x == 0) && (y == 1 || y == 2)) continue;
                    // Panoramic windows
                    boolean win = y >= 2 && y <= 3 && ((z == 0 && Math.abs(x) >= 2 && Math.abs(x) <= 3)
                            || (z == 8 && Math.abs(x) <= 2)
                            || ((x == -4 || x == 4) && z >= 2 && z <= 6));
                    if (win) put(p, x, y, z, Blocks.GLASS_PANE);
                    else if ((Math.abs(x) == 4 && (z == 0 || z == 8)) || y == 4) put(p, x, y, z, Blocks.GRAY_CONCRETE);
                    else put(p, x, y, z, Blocks.WHITE_CONCRETE);
                }
            }
        }
        // Flat modern overhang roof with recessed lighting
        for (int x = -4; x <= 4; x++) {
            for (int z = 0; z <= 8; z++) {
                boolean lamp = (Math.abs(x) == 2 && (z == 2 || z == 6));
                put(p, x, 5, z, lamp ? Blocks.SEA_LANTERN : Blocks.WHITE_CONCRETE);
            }
        }
        // Interior essentials
        put(p, -3, 1, 7, Blocks.CRAFTING_TABLE);
        put(p, -2, 1, 7, Blocks.FURNACE);
        put(p, 2, 1, 7, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        put(p, 3, 1, 7, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        put(p, -3, 1, 2, Blocks.LANTERN);
        put(p, 3, 1, 2, Blocks.LANTERN);
        return new Blueprint("casa_moderna", 3, "9×6×9", p);
    }

    private static Blueprint buildWoodCabin() {
        List<Placement> p = new ArrayList<>();
        for (int x = -4; x <= 4; x++) {
            for (int z = 0; z <= 8; z++) {
                put(p, x, 0, z, (x == -4 || x == 4 || z == 0 || z == 8) ? Blocks.COBBLESTONE : Blocks.OAK_PLANKS);
            }
        }
        for (int y = 1; y <= 3; y++) {
            for (int x = -4; x <= 4; x++) {
                for (int z = 0; z <= 8; z++) {
                    boolean edge = x == -4 || x == 4 || z == 0 || z == 8;
                    if (!edge) continue;
                    if (z == 0 && x == 0 && (y == 1 || y == 2)) continue;
                    boolean pillar = (x == -4 || x == 4) && (z == 0 || z == 8);
                    boolean win = y == 2 && ((z == 8 && Math.abs(x) == 2) || ((x == -4 || x == 4) && z == 4));
                    if (pillar) put(p, x, y, z, Blocks.OAK_LOG);
                    else if (win) put(p, x, y, z, Blocks.GLASS_PANE);
                    else put(p, x, y, z, Blocks.OAK_PLANKS);
                }
            }
        }
        // Stepped pitched roof
        for (int z = 0; z <= 8; z++) {
            for (int x = -4; x <= 4; x++) put(p, x, 4, z, Blocks.SPRUCE_PLANKS);
            for (int x = -3; x <= 3; x++) put(p, x, 5, z, Blocks.SPRUCE_PLANKS);
            for (int x = -2; x <= 2; x++) put(p, x, 6, z, Blocks.SPRUCE_PLANKS);
        }
        put(p, -3, 1, 7, Blocks.CRAFTING_TABLE);
        put(p, -2, 1, 7, Blocks.FURNACE);
        put(p, 2, 1, 7, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        put(p, 0, 3, 4, Blocks.LANTERN);
        return new Blueprint("casa_madeira", 2, "9×7×9", p);
    }

    private static Blueprint buildFactoryHall() {
        List<Placement> p = new ArrayList<>();
        // 13x7x13 spacious industrial hall for multiblocks and racks
        for (int x = -6; x <= 6; x++) {
            for (int z = 0; z <= 12; z++) {
                boolean border = x == -6 || x == 6 || z == 0 || z == 12;
                put(p, x, 0, z, border ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
            }
        }
        for (int y = 1; y <= 5; y++) {
            for (int x = -6; x <= 6; x++) {
                for (int z = 0; z <= 12; z++) {
                    boolean border = x == -6 || x == 6 || z == 0 || z == 12;
                    if (!border) continue;
                    // Wide front doorway (3x3)
                    if (z == 0 && Math.abs(x) <= 1 && y <= 3) continue;
                    boolean pillar = (Math.abs(x) == 6 && (z == 0 || z == 6 || z == 12)) || (z == 0 && Math.abs(x) == 2);
                    boolean win = y >= 3 && y <= 4 && !pillar && ((x == -6 || x == 6) && z % 2 == 0);
                    if (pillar) put(p, x, y, z, Blocks.DEEPSLATE_TILES);
                    else if (win) put(p, x, y, z, Blocks.GLASS);
                    else put(p, x, y, z, Blocks.STONE_BRICKS);
                }
            }
        }
        for (int x = -6; x <= 6; x++) {
            for (int z = 0; z <= 12; z++) {
                boolean lamp = (Math.abs(x) == 3 && (z == 3 || z == 6 || z == 9));
                put(p, x, 6, z, lamp ? Blocks.GLOWSTONE : Blocks.POLISHED_ANDESITE);
            }
        }
        return new Blueprint("galpao_fabrica", 3, "13×7×13", p);
    }

    private static Blueprint buildAntennaTower() {
        List<Placement> p = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) put(p, x, 0, z, Blocks.STONE_BRICKS);
        }
        for (int y = 1; y <= 10; y++) {
            put(p, -2, y, 0, Blocks.IRON_BARS);
            put(p, 2, y, 0, Blocks.IRON_BARS);
            put(p, -2, y, 4, Blocks.IRON_BARS);
            put(p, 2, y, 4, Blocks.IRON_BARS);
            if (y % 4 == 0) {
                for (int x = -2; x <= 2; x++) {
                    for (int z = 0; z <= 4; z++) {
                        if (x == 0 && z == 2) continue;
                        put(p, x, y, z, Blocks.POLISHED_ANDESITE);
                    }
                }
            }
            put(p, 0, y, 3, Blocks.STONE_BRICKS);
            put(p, 0, y, 2, Blocks.LADDER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) put(p, x, 11, z, Blocks.POLISHED_ANDESITE);
        }
        put(p, 0, 12, 2, Blocks.SEA_LANTERN);
        return new Blueprint("torre_antena", 2, "5×13×5", p);
    }

    private static Blueprint buildWheatFarm() {
        List<Placement> p = new ArrayList<>();
        // 7x7 irrigated crop field + Mechanical Harvester + rear chest!
        for (int x = -4; x <= 4; x++) {
            for (int z = 1; z <= 9; z++) {
                boolean rim = x == -4 || x == 4 || z == 1 || z == 9;
                if (rim) put(p, x, 0, z, Blocks.STONE_BRICKS);
                else if (x == 0 && z == 5) {
                    put(p, x, 0, z, Blocks.WATER);
                    put(p, x, 1, z, Blocks.SEA_LANTERN);
                } else {
                    put(p, x, 0, z, Blocks.FARMLAND);
                    put(p, x, 1, z, Blocks.WHEAT);
                }
            }
        }
        // Harvester facing +Z (into field) with chest behind it at z=-1
        put(p, 0, 1, 1, ModBlocks.MECHANICAL_HARVESTER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        put(p, 0, 1, 0, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        put(p, -4, 1, 1, Blocks.LANTERN);
        put(p, 4, 1, 1, Blocks.LANTERN);
        put(p, -4, 1, 9, Blocks.LANTERN);
        put(p, 4, 1, 9, Blocks.LANTERN);
        return new Blueprint("farm_trigo", 3, "9×3×10", p);
    }

    private static Blueprint buildWoodFarm() {
        List<Placement> p = new ArrayList<>();
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                boolean rim = x == -3 || x == 3 || z == 0 || z == 6;
                put(p, x, 0, z, rim ? Blocks.STONE_BRICKS : Blocks.DIRT);
            }
        }
        // Sapling spot + Mechanical Saw facing it + Chest behind Saw
        put(p, 0, 1, 3, Blocks.OAK_SAPLING);
        put(p, 0, 1, 2, ModBlocks.MECHANICAL_SAW.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        put(p, 0, 1, 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        put(p, -2, 1, 1, Blocks.LANTERN);
        put(p, 2, 1, 1, Blocks.LANTERN);
        put(p, -2, 1, 5, Blocks.LANTERN);
        put(p, 2, 1, 5, Blocks.LANTERN);
        return new Blueprint("farm_madeira", 3, "7×3×7", p);
    }

    private static Blueprint buildStoneFarm() {
        List<Placement> p = new ArrayList<>();
        // Safe stone generator + Mechanical Drill facing the stone block + Chest behind Drill
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) put(p, x, 0, z, Blocks.COBBLESTONE);
        }
        put(p, -2, 1, 2, Blocks.STONE_BRICKS);
        put(p, -1, 1, 2, Blocks.WATER);
        put(p, 0, 1, 2, Blocks.COBBLESTONE);
        put(p, 1, 1, 2, Blocks.LAVA);
        put(p, 2, 1, 2, Blocks.STONE_BRICKS);
        put(p, 0, 1, 3, Blocks.STONE_BRICKS);
        put(p, -1, 1, 3, Blocks.STONE_BRICKS);
        put(p, 1, 1, 3, Blocks.STONE_BRICKS);
        // Drill pointing South (+Z) at (0,1,2)
        put(p, 0, 1, 1, ModBlocks.MECHANICAL_DRILL.get().defaultBlockState().setValue(net.minecraft.world.level.block.DirectionalBlock.FACING, Direction.SOUTH));
        put(p, 0, 1, 0, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        return new Blueprint("farm_pedra", 2, "5×3×5", p);
    }
}

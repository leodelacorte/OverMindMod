package com.modtek.gametest;

import com.modtek.ModTek;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

/** "Jogador maluco": usa tudo de todo jeito em TODOS os blocos, itens e criaturas e confere que nada quebra nem duplica. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AbusoTests {
    private static final String BOX = "caixa_teste";
    private static final BlockPos P = new BlockPos(8, 3, 8);
    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private AbusoTests() {}

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "maluco"));
        BlockPos a = h.absolutePos(P.north(2));
        p.moveTo(a.getX() + .5, a.getY(), a.getZ() + .5, 0, 0);
        return p;
    }

    private static List<Block> blocks() {
        List<Block> out = new ArrayList<>();
        for (Block b : ForgeRegistries.BLOCKS) if (ours(ForgeRegistries.BLOCKS.getKey(b))) out.add(b);
        return out;
    }

    private static List<Item> items() {
        List<Item> out = new ArrayList<>();
        for (Item i : ForgeRegistries.ITEMS) if (ours(ForgeRegistries.ITEMS.getKey(i))) out.add(i);
        return out;
    }

    private static boolean ours(net.minecraft.resources.ResourceLocation id) {
        return id != null && id.getNamespace().equals(ModTek.MOD_ID);
    }

    private static String why(Throwable e) {
        StackTraceElement at = e.getStackTrace().length == 0 ? null : e.getStackTrace()[0];
        for (StackTraceElement s : e.getStackTrace()) if (s.getClassName().startsWith("com.modtek") && !s.getClassName().contains("gametest")) { at = s; break; }
        return e.getClass().getSimpleName() + ": " + e.getMessage() + " @ " + at;
    }

    private static void end(GameTestHelper h, java.util.Collection<String> bad) {
        for (String s : bad) LogUtils.getLogger().error("[ABUSO] {}", s);
        if (!bad.isEmpty()) h.fail(bad.size() + " problemas: " + bad);
        h.succeed();
    }

    private static void eachBlockEntity(GameTestHelper h, java.util.Collection<String> bad, Consumer<BlockEntity> what) {
        for (Block b : blocks()) {
            if (!(b instanceof EntityBlock)) continue;
            h.setBlock(P, b);
            BlockEntity be = h.getLevel().getBlockEntity(h.absolutePos(P));
            if (be != null) {
                try {
                    what.accept(be);
                } catch (Throwable e) {
                    bad.add(ForgeRegistries.BLOCKS.getKey(b).getPath() + " " + why(e));
                }
            }
            h.setBlock(P, Blocks.AIR);
        }
    }

    private static String name(BlockEntity be) {
        return ForgeRegistries.BLOCKS.getKey(be.getBlockState().getBlock()).getPath();
    }

    /** Clicar em todo bloco: mao vazia, chave, balde, graveto; em pe e agachado. */
    @GameTest(template = BOX)
    public static void abusoCliqueEmTodoBloco(GameTestHelper h) {
        TreeSet<String> bad = new TreeSet<>();
        List<ItemStack> hands = List.of(ItemStack.EMPTY, new ItemStack(com.modtek.core.ModItems.ENGINEERING_WRENCH.get()),
                new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.BUCKET), new ItemStack(Items.STICK, 64));
        for (Block b : blocks()) {
            ServerPlayer p = player(h);
            for (ItemStack hand : hands) for (boolean sneak : new boolean[]{false, true}) {
                try {
                    h.setBlock(P, b);
                    p.setItemInHand(InteractionHand.MAIN_HAND, hand.copy());
                    p.setShiftKeyDown(sneak);
                    BlockPos a = h.absolutePos(P);
                    var hit = new BlockHitResult(Vec3.atCenterOf(a), Direction.NORTH, a, false);
                    p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
                    h.getLevel().getBlockState(a).attack(h.getLevel(), a, p);
                } catch (Throwable e) {
                    bad.add(ForgeRegistries.BLOCKS.getKey(b).getPath() + " " + why(e));
                }
            }
            p.closeContainer();
            h.setBlock(P, Blocks.AIR);
        }
        end(h, bad);
    }

    /** Usar todo item: no ar, no chao, num mob, batendo, parado na mochila. */
    @GameTest(template = BOX)
    public static void abusoUsarTodoItem(GameTestHelper h) {
        TreeSet<String> bad = new TreeSet<>();
        for (Item item : items()) {
            ServerPlayer p = player(h);
            p.getAbilities().instabuild = false;
            LivingEntity cow = h.spawn(EntityType.COW, P.east(2));
            BlockPos a = h.absolutePos(P);
            try {
                for (boolean sneak : new boolean[]{false, true}) {
                    p.setShiftKeyDown(sneak);
                    h.setBlock(P, Blocks.STONE);
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                    ItemStack s = p.getMainHandItem();
                    s.inventoryTick(h.getLevel(), p, 0, true);
                    s.interactLivingEntity(p, cow, InteractionHand.MAIN_HAND);
                    s.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(a), Direction.UP, a, false)));
                    s = new ItemStack(item);
                    p.setItemInHand(InteractionHand.MAIN_HAND, s);
                    s.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                    if (p.isUsingItem()) for (int i = 0; i < 40 && p.isUsingItem(); i++) s.onUseTick(h.getLevel(), p, Math.max(0, s.getUseDuration() - i));
                    p.releaseUsingItem();
                    new ItemStack(item).finishUsingItem(h.getLevel(), p);
                    new ItemStack(item).hurtEnemy(cow, p);
                    h.setBlock(P.above(), Blocks.AIR);
                }
            } catch (Throwable e) {
                bad.add(ForgeRegistries.ITEMS.getKey(item).getPath() + " " + why(e));
            }
            cow.discard();
            p.discard();
        }
        h.setBlock(P, Blocks.AIR);
        h.killAllEntities();
        end(h, bad);
    }

    private static Map<String, Integer> count(AbstractContainerMenu m) {
        Map<String, Integer> out = new TreeMap<>();
        for (Slot s : m.slots) if (!s.getItem().isEmpty()) out.merge(s.getItem().getItem().toString(), s.getItem().getCount(), Integer::sum);
        if (!m.getCarried().isEmpty()) out.merge(m.getCarried().getItem().toString(), m.getCarried().getCount(), Integer::sum);
        return out;
    }

    /** Toda tela: shift-clique em todo slot com itens variados nao cria nem apaga item; botoes com numero absurdo nao quebram. */
    @GameTest(template = BOX)
    public static void abusoTelasNaoDuplicam(GameTestHelper h) {
        TreeSet<String> bad = new TreeSet<>();
        List<Item> all = new ArrayList<>(items());
        all.addAll(List.of(Items.QUARTZ, Items.IRON_INGOT, Items.COAL, Items.GOLD_INGOT, Items.DIAMOND, Items.AMETHYST_SHARD, Items.NETHER_STAR,
                Items.WATER_BUCKET, Items.LAVA_BUCKET, Items.COPPER_INGOT, Items.REDSTONE, Items.RAW_IRON, Items.IRON_ORE, Items.BLUE_ICE));
        int[] menus = {0};
        eachBlockEntity(h, bad, be -> {
            if (!(be instanceof MenuProvider mp)) return;
            ServerPlayer p = player(h);
            AbstractContainerMenu m = mp.createMenu(7, p.getInventory(), p);
            if (m == null) return;
            menus[0]++;
            for (int from = 0; from < all.size(); from += 36) {
                p.getInventory().clearContent();
                for (int i = 0; i < 36 && from + i < all.size(); i++) {
                    ItemStack s = new ItemStack(all.get(from + i));
                    s.setCount(Math.min(5, s.getMaxStackSize()));
                    p.getInventory().setItem(i, s);
                }
                for (int round = 0; round < 2; round++) for (int i = 0; i < m.slots.size(); i++) {
                    Map<String, Integer> before = count(m);
                    String what = m.slots.get(i).getItem().toString();
                    m.clicked(i, 0, ClickType.QUICK_MOVE, p);
                    if (!before.equals(count(m))) bad.add(name(be) + " slot " + i + " mudou a conta com " + what);
                }
            }
            for (int id : new int[]{-1, 0, 1, 2, 3, 4, 5, 9, 15, 63, 100, 999, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
                try {
                    m.clickMenuButton(p, id);
                } catch (Throwable e) {
                    bad.add(name(be) + " botao " + id + " " + why(e));
                }
            }
            m.broadcastChanges();
            p.getInventory().clearContent();
            m.removed(p);
        });
        LogUtils.getLogger().info("[ABUSO] telas testadas: {}", menus[0]);
        end(h, bad);
    }

    /** Tubos e cabos: simular tem que dar o mesmo que fazer, nada negativo, nada acima do limite. */
    @GameTest(template = BOX)
    public static void abusoPortasSaoHonestas(GameTestHelper h) {
        TreeSet<String> bad = new TreeSet<>();
        List<Item> all = new ArrayList<>(items());
        all.addAll(List.of(Items.QUARTZ, Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.AMETHYST_SHARD, Items.RAW_IRON, Items.COBBLESTONE));
        eachBlockEntity(h, bad, be -> {
            for (Direction d : SIDES) {
                be.getCapability(ForgeCapabilities.ENERGY, d).ifPresent(e -> {
                    int s = e.getEnergyStored();
                    int sim = e.receiveEnergy(1000, true);
                    if (e.getEnergyStored() != s) bad.add(name(be) + " energia: simular alterou");
                    int real = e.receiveEnergy(1000, false);
                    if (sim != real) bad.add(name(be) + " energia: simulou " + sim + " e recebeu " + real);
                    e.receiveEnergy(-500, false);
                    e.extractEnergy(-500, false);
                    e.receiveEnergy(Integer.MAX_VALUE, false);
                    if (e.getEnergyStored() < 0 || e.getEnergyStored() > e.getMaxEnergyStored()) bad.add(name(be) + " energia fora do limite " + e.getEnergyStored());
                });
                be.getCapability(ForgeCapabilities.FLUID_HANDLER, d).ifPresent(t -> {
                    for (var f : ForgeRegistries.FLUIDS) {
                        if (!f.isSource(f.defaultFluidState())) continue;
                        FluidStack fs = new FluidStack(f, 1000);
                        int sim = t.fill(fs, IFluidHandler.FluidAction.SIMULATE), real = t.fill(fs, IFluidHandler.FluidAction.EXECUTE);
                        if (sim != real) bad.add(name(be) + " fluido: simulou " + sim + " e recebeu " + real);
                        int ds = t.drain(700, IFluidHandler.FluidAction.SIMULATE).getAmount(), dr = t.drain(700, IFluidHandler.FluidAction.EXECUTE).getAmount();
                        if (ds != dr) bad.add(name(be) + " fluido: simulou tirar " + ds + " e tirou " + dr);
                    }
                });
                be.getCapability(ForgeCapabilities.ITEM_HANDLER, d).ifPresent(inv -> {
                    for (Item item : all) for (int slot = 0; slot < inv.getSlots(); slot++) {
                        ItemStack in = new ItemStack(item, new ItemStack(item).getMaxStackSize());
                        int max = in.getCount();
                        int sim = inv.insertItem(slot, in.copy(), true).getCount();
                        int before = inv.getStackInSlot(slot).getCount();
                        int real = inv.insertItem(slot, in, false).getCount();
                        if (in.getCount() != max) bad.add(name(be) + " item: mexeu na pilha de quem entrega");
                        if (sim != real) bad.add(name(be) + " item: simulou sobra " + sim + " e sobrou " + real + " (" + item + ")");
                        if (inv.getStackInSlot(slot).getCount() - before > max - real) bad.add(name(be) + " item: duplicou " + item);
                        int es = inv.extractItem(slot, 64, true).getCount(), er = inv.extractItem(slot, 64, false).getCount();
                        if (es != er) bad.add(name(be) + " item: simulou tirar " + es + " e tirou " + er);
                    }
                });
            }
        });
        end(h, bad);
    }

    /** Toda criatura do mod nasce, vive 2 s, salva, carrega, apanha e morre. */
    @GameTest(template = BOX)
    public static void abusoCriaturas(GameTestHelper h) {
        TreeSet<String> bad = new TreeSet<>();
        ServerPlayer p = player(h);
        for (EntityType<?> t : ForgeRegistries.ENTITY_TYPES) {
            if (!ours(ForgeRegistries.ENTITY_TYPES.getKey(t))) continue;
            try {
                Entity e = t.create(h.getLevel());
                if (e == null) continue;
                e.moveTo(Vec3.atCenterOf(h.absolutePos(P)));
                h.getLevel().addFreshEntity(e);
                for (int i = 0; i < 40 && !e.isRemoved(); i++) e.tick();
                e.interact(p, InteractionHand.MAIN_HAND);
                var tag = e.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                e.load(tag);
                e.hurt(h.getLevel().damageSources().playerAttack(p), 1f);
                e.hurt(h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
                e.discard();
            } catch (Throwable e) {
                bad.add(ForgeRegistries.ENTITY_TYPES.getKey(t).getPath() + " " + why(e));
            }
        }
        h.killAllEntities();
        end(h, bad);
    }

    /** Peso de cada maquina parada/ligada na tomada: nenhuma pode custar mais de 0,5 ms por tick em media. */
    @GameTest(template = BOX)
    @SuppressWarnings("unchecked")
    public static void pesoDeCadaMaquina(GameTestHelper h) {
        TreeSet<String> bad = new TreeSet<>();
        List<Map.Entry<Double, String>> cost = new ArrayList<>();
        eachBlockEntity(h, bad, be -> {
            var state = be.getBlockState();
            var ticker = (BlockEntityTicker<BlockEntity>) state.getTicker(h.getLevel(), (BlockEntityType<BlockEntity>) be.getType());
            if (ticker == null) return;
            be.getCapability(ForgeCapabilities.ENERGY).ifPresent(e -> { for (int i = 0; i < 50; i++) e.receiveEnergy(1_000_000, false); });
            for (int i = 0; i < 400; i++) ticker.tick(h.getLevel(), be.getBlockPos(), state, be);
            long t0 = System.nanoTime();
            for (int i = 0; i < 1000 && !be.isRemoved(); i++) ticker.tick(h.getLevel(), be.getBlockPos(), be.getBlockState(), be);
            double us = (System.nanoTime() - t0) / 1e6;
            cost.add(Map.entry(us, name(be)));
            if (us > 500) bad.add(name(be) + " custa " + Math.round(us) + " us por tick");
        });
        cost.sort((a, b) -> Double.compare(b.getKey(), a.getKey()));
        for (int i = 0; i < Math.min(12, cost.size()); i++) LogUtils.getLogger().info("[PESO] {} us/tick {}", String.format("%.2f", cost.get(i).getKey()), cost.get(i).getValue());
        h.killAllEntities();
        end(h, bad);
    }
}

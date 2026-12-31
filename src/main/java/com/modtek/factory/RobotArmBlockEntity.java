package com.modtek.factory;

import com.modtek.ModTek;
import net.minecraftforge.registries.ForgeRegistries;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import com.modtek.core.logistics.ConveyorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Braco robotico. Atras: bau, esteira ou maquina de onde vem o material; na frente: esteira, maquina ou bau.
 * Etapa marcada: monta a peca no que passa. Fabricar: faz qualquer item com receita de bancada. Filtro: leva o item de
 * tras para a frente. Sem nada: tira da frente e guarda atras.
 */
public class RobotArmBlockEntity extends BlockEntity {
    public static final int FE = 20, BUFFER = 8_000;

    public enum Tool { GRIPPER, WELDER, PRESS, WRENCH }

    /** O que o ciclo em andamento esta fazendo, e quanto ele dura (ticks). */
    public enum Job {
        NONE(0), WORK(60), FEED(36), UNLOAD(36), CRAFT(60);

        public final int ticks;

        Job(int ticks) { this.ticks = ticks; }
    }

    private final MachineEnergyStorage energy = new MachineEnergyStorage(BUFFER, 400, this::setChanged);
    private final LazyOptional<MachineEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private int step = -1;
    private ItemStack filter = ItemStack.EMPTY, parts = ItemStack.EMPTY, held = ItemStack.EMPTY;
    /** O que aparece na garra sem estar de fato nela (material sendo usado). */
    private ItemStack shown = ItemStack.EMPTY, craft = ItemStack.EMPTY;
    private Job job = Job.NONE;
    /** Controlado pelo PC (so faz o que for pedido) e quanto falta do pedido (-1 = sem limite). */
    private boolean pc;
    private int quota = -1;
    private int time;
    /** 0 parado, 1 trabalhando, 2 esperando peca ou lugar, 3 sem energia. */
    private int state;

    public RobotArmBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.ROBOT_ARM.get(), pos, s); }

    public Job job() { return job; }
    public int time() { return time; }
    public int state() { return state; }
    public ItemStack held() { return held.isEmpty() ? shown : held; }
    public ItemStack craft() { return craft; }
    public boolean pc() { return pc; }

    /** Melhorias postas no braco: velocidade e eficiencia, ate 4 de cada. {@code boost}: a IA acelerando um pedido. */
    private int speed, thrift, boost;
    private float pace, clientPace;

    public int speed() { return speed; }
    public int thrift() { return thrift; }
    public int cost() { return Math.max(1, Math.round((FE - 4 * thrift) * FactoryBrainBlockEntity.energy(mind))); }
    /** Ligado a um Cerebro da Fabrica: -1 nao, ou o nivel (0 a 4) dela no que este braco faz. */
    private int mind = -1;
    public int mind() { return mind; }

    /** O que este braco fabrica (vazio quando so leva coisa de um lado para o outro). */
    @Nullable
    private Item making() {
        LineRecipes.Step r = step();
        return r != null ? r.resultItem() : craft.isEmpty() ? null : craft.getItem();
    }

    /** Uma vez por segundo procura o cerebro; so ocupa a memoria dela enquanto trabalha. */
    private void link() {
        FactoryBrainBlockEntity b = FactoryBrainBlockEntity.near(level, worldPosition);
        int now = b == null ? -1 : b.think(worldPosition, job == Job.WORK || job == Job.CRAFT ? making() : null);
        if (now == mind || now == 0 && mind > 0 && job == Job.NONE) return;             // entre um ciclo e outro mantem o nivel
        mind = now;
        sync();
    }

    /** Uma peca pronta: a IA aprende ela e, um pouco, as parentes (as que entram nela e as que a usam). */
    private void teach(Item made, List<Item> kin) {
        FactoryBrainBlockEntity b = FactoryBrainBlockEntity.near(level, worldPosition);
        if (b == null) return;
        List<Item> all = new ArrayList<>(kin);
        for (LineRecipes.Step r : LineRecipes.ALL) if (r.baseItem() == made || r.partItem() == made) all.add(r.resultItem());
        all.removeIf(i -> !ModTek.MOD_ID.equals(ForgeRegistries.ITEMS.getKey(i).getNamespace()));   // so o que a fabrica faz
        b.learn(made, all);
    }
    public void boost(int b) { boost = b; sync(); }

    /** Quantos passos de trabalho este tique rende. */
    private float rate() { return 1 + .5f * (speed + (quota > 0 ? boost : 0)) + FactoryBrainBlockEntity.speed(mind); }

    public boolean install(com.modtek.core.machine.UpgradeItem.Type t) {
        if (t == com.modtek.core.machine.UpgradeItem.Type.SPEED && speed < 4) speed++;
        else if (t == com.modtek.core.machine.UpgradeItem.Type.EFFICIENCY && thrift < 4) thrift++;
        else return false;
        sync();
        return true;
    }

    public void dropUpgrades() {
        if (level == null) return;
        if (speed > 0) Block.popResource(level, worldPosition, new ItemStack(com.modtek.core.ModItems.SPEED_UPGRADE.get(), speed));
        if (thrift > 0) Block.popResource(level, worldPosition, new ItemStack(com.modtek.core.ModItems.EFFICIENCY_UPGRADE.get(), thrift));
        speed = thrift = 0;
    }
    public int quota() { return quota; }

    /** O braco passa a esperar pedidos do PC. */
    public void setPc() {
        drop();
        step = -1;
        filter = craft = ItemStack.EMPTY;
        pc = true;
        quota = -1;
        reset();
    }

    /** Pedido do PC: fabricar {@code n} de {@code item} (braco livre) ou limitar o que ele ja faz. */
    public void order(@Nullable Item item, int n) {
        if (pc && item != null) {
            craft = new ItemStack(item);
            filter = ItemStack.EMPTY;
        }
        quota = n;
        reset();
    }

    public void cancel() {
        quota = -1;
        if (pc) craft = ItemStack.EMPTY;
        reset();
    }

    private void produced(int n) {
        if (quota < 0) return;
        quota = Math.max(0, quota - n);
        if (quota == 0 && pc) craft = ItemStack.EMPTY;
        sync();
    }
    public ItemStack parts() { return parts; }

    @Nullable
    public LineRecipes.Step step() { return step < 0 || step >= LineRecipes.ALL.size() ? null : LineRecipes.ALL.get(step); }

    public Tool tool() {
        LineRecipes.Step r = step();
        if (r == null) return craft.isEmpty() ? Tool.GRIPPER : Tool.WELDER;
        return switch (r.result()) {
            case "motor_rotor" -> Tool.PRESS;
            case "drive_motor", "speed_upgrade", "efficiency_upgrade", "range_upgrade", "servo_motor", "robotic_limb" -> Tool.WRENCH;
            default -> Tool.WELDER;
        };
    }

    public void setStep(@Nullable LineRecipes.Step r) {
        drop();
        step = r == null ? -1 : LineRecipes.ALL.indexOf(r);
        pc = false;
        quota = -1;
        filter = craft = ItemStack.EMPTY;
        reset();
    }

    public void setFilter(ItemStack s) {
        drop();
        step = -1;
        craft = ItemStack.EMPTY;
        pc = false;
        quota = -1;
        filter = s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(1);
        reset();
    }

    /** Fabricar este item. */
    public void setCraft(ItemStack s) {
        drop();
        step = -1;
        filter = ItemStack.EMPTY;
        pc = false;
        quota = -1;
        craft = s.copyWithCount(1);
        reset();
    }

    /**
     * Clicar com um item passa pelo que o braco sabe fazer com ele: montar (se e peca de uma etapa), fabricar (se tem
     * receita) e levar de tras para a frente.
     */
    public void cycle(ItemStack in) {
        List<Runnable> options = new ArrayList<>();
        int at = -1;
        if (in.is(com.modtek.core.ModItems.CONTROL_BOARD.get())) {                  // a placa de controle liga o braco ao PC
            if (pc) at = 0;
            options.add(this::setPc);
        }
        for (LineRecipes.Step r : LineRecipes.ALL) {
            if (!in.is(r.partItem())) continue;
            if (step() == r) at = options.size();
            options.add(() -> setStep(r));
        }
        if (level != null && !Recipes.of(level, in.getItem()).isEmpty()) {
            if (craft.is(in.getItem())) at = options.size();
            options.add(() -> setCraft(in));
        }
        if (filter.is(in.getItem())) at = options.size();
        options.add(() -> setFilter(in));
        options.get((at + 1) % options.size()).run();
    }

    public void drop() {
        if (level == null) return;
        for (ItemStack s : new ItemStack[]{parts, held}) if (!s.isEmpty()) Block.popResource(level, worldPosition, s);
        parts = held = shown = ItemStack.EMPTY;
    }

    private void reset() {
        job = Job.NONE;
        shown = ItemStack.EMPTY;
        time = 0;
        state = 0;
        sync();
    }

    public Component report() {
        LineRecipes.Step r = step();
        Component what = pc && craft.isEmpty() ? Component.translatable("message.modtek.arm.pc")
                : r != null ? Component.translatable("message.modtek.arm.work", r.partItem().getDescription(), r.count(), r.baseItem().getDescription(), r.resultItem().getDescription())
                : !craft.isEmpty() ? Component.translatable("message.modtek.arm.craft", craft.getHoverName())
                : !filter.isEmpty() ? Component.translatable("message.modtek.arm.feed", filter.getHoverName())
                : Component.translatable("message.modtek.arm.unload");
        Component how = quota == 0 ? Component.translatable("message.modtek.arm.done") : Component.translatable("message.modtek.arm.state" + state);
        if (quota > 0) how = Component.translatable("message.modtek.arm.left", how, quota);
        if (speed > 0 || thrift > 0) how = Component.translatable("message.modtek.arm.level", how, speed, thrift);
        if (mind >= 0) how = Component.translatable("message.modtek.arm.mind", how, FactoryBrainBlockEntity.levelName(mind));
        return Component.translatable("message.modtek.arm", what, how, energy.getEnergyStored());
    }

    public void charge(int fe) { energy.receiveEnergy(fe, false); }

    private Direction facing() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }

    @Nullable
    private ConveyorBlockEntity belt() {
        BlockPos at = worldPosition.relative(facing());
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof ConveyorBlockEntity c ? c : null;
    }

    @Nullable
    private IItemHandler inventory(BlockPos at, Direction side) {
        if (!level.isLoaded(at)) return null;
        BlockEntity be = level.getBlockEntity(at);
        return be == null ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
    }

    /** O que esta atras: bau, esteira ou a saida de uma maquina (por baixo). */
    @Nullable
    private IItemHandler chest() { return inventory(worldPosition.relative(facing().getOpposite()), Direction.DOWN); }

    /** Onde guardar, atras: a mesma face por onde uma esteira entraria. */
    @Nullable
    private IItemHandler back(ItemStack s) {
        BlockPos at = worldPosition.relative(facing().getOpposite());
        return inventory(at, level.getBlockEntity(at) instanceof ConveyorBlockEntity ? Direction.UP : ConveyorBlockEntity.entry(level, at, s, facing().getOpposite()));
    }

    /** Onde por, na frente, quando nao e esteira: fornalha recebe o que assa por cima e o combustivel pelo lado. */
    @Nullable
    private IItemHandler into(ItemStack s) {
        BlockPos at = worldPosition.relative(facing());
        return inventory(at, ConveyorBlockEntity.entry(level, at, s, facing()));
    }

    /** A saida do que esta na frente, quando nao e esteira. */
    @Nullable
    private IItemHandler out() { return inventory(worldPosition.relative(facing()), Direction.DOWN); }

    /** So no cliente: quanto a garra esta fechada (0..1), para fechar aos poucos. */
    public float grip, gripPrev;

    public void clientTick() {
        gripPrev = grip;
        grip += ((held().isEmpty() ? 0 : 1) - grip) * .4f;
        if (job != Job.NONE && state == 1) {
            clientPace += rate();
            int n = (int) clientPace;
            clientPace -= n;
            time = Math.min(job.ticks, time + n);
        }
    }

    public void tick() {
        if (!(level instanceof ServerLevel sl)) return;
        if ((level.getGameTime() + worldPosition.asLong()) % 20 == 0) link();
        ConveyorBlockEntity belt = belt();
        if (belt != null && energy.getEnergyStored() < BUFFER / 2) energy.setStored(energy.getEnergyStored() + belt.drain(100));
        LineRecipes.Step r = step();
        // a peca que este braco trabalha espera na frente dele, mesmo com o braco ocupado
        if (belt != null && r != null) for (ConveyorBlockEntity.Load a : belt.loads())
            if (a.stack.is(r.baseItem()) && a.pos >= .2f && a.pos <= .55f) {
                belt.hold(a, 100);
                break;
            }
        if (belt != null && !craft.isEmpty() && job != Job.UNLOAD)                      // ingrediente na esteira espera
            for (ConveyorBlockEntity.Load a : belt.loads())
                if (a.pos >= .2f && a.pos <= .55f && !a.stack.is(craft.getItem())
                        && Recipes.of(level, craft.getItem()).stream().anyMatch(c -> c.needs().stream().anyMatch(in -> in.test(a.stack)))) {
                    belt.hold(a, 100);
                    break;
                }
        if (job == Job.NONE) {
            if (level.getGameTime() % 4 != 0) return;
            start(belt, r);
            return;
        }
        pace += rate();
        for (; pace >= 1 && job != Job.NONE; pace--) {
            if (energy.getEnergyStored() < cost()) {
                state(3);
                break;
            }
            energy.setStored(energy.getEnergyStored() - cost());
            state(1);
            time++;
            if (job == Job.WORK) work(sl, belt, r);
            else if (job == Job.CRAFT) craft(sl, belt);
            else if (job == Job.FEED) feed(belt);
            else unload(belt);
        }
        if (job == Job.NONE) pace = 0;
        setChanged();
    }

    private void start(@Nullable ConveyorBlockEntity belt, @Nullable LineRecipes.Step r) {
        IItemHandler chest = chest();
        if (chest == null) {
            state(2);
            return;
        }
        Job next = null;
        if (quota == 0 || pc && craft.isEmpty()) state(0);
        else if (r != null) {
            ConveyorBlockEntity.Load base = belt == null ? null : base(belt, r);
            if (belt == null) state(2);
            else if (base == null) state(0);
            else if (parts.getCount() + count(chest, r.partItem()) < r.count()) state(2);
            else next = Job.WORK;
        } else if (!craft.isEmpty()) {
            Recipes.Craft c = craftable(chest, belt);
            if (c != null && roomFor(belt, c.result())) next = Job.CRAFT;
            else state(2);
        } else if (!filter.isEmpty()) {
            ItemStack one = filter.copyWithCount(1);
            if (belt != null ? !belt.loads().isEmpty() : !accepts(into(one), one)) state(0);
            else if (count(chest, filter.getItem()) == 0) state(2);
            else next = Job.FEED;
        } else if (belt != null) {
            if (belt.loads().stream().anyMatch(a -> a.pos >= .25f && accepts(back(a.stack), a.stack))) next = Job.UNLOAD;
            else state(0);
        } else if (!ready(out()).isEmpty()) next = Job.UNLOAD;
        else state(0);
        if (next != null) {
            job = next;
            time = 0;
            state = energy.getEnergyStored() < FE ? 3 : 1;
            sync();
        }
    }

    private static boolean accepts(@Nullable IItemHandler h, ItemStack s) {
        return h != null && ItemHandlerHelper.insertItemStacked(h, s.copy(), true).getCount() < s.getCount();
    }

    /** O primeiro item da saida da maquina que tem para onde ir. */
    private ItemStack ready(@Nullable IItemHandler h) {
        if (h != null) for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.extractItem(i, 64, true);
            if (!s.isEmpty() && accepts(back(s), s)) return s;
        }
        return ItemStack.EMPTY;
    }

    private boolean roomFor(@Nullable ConveyorBlockEntity belt, ItemStack s) { return belt != null || accepts(into(s), s); }

    /** Uma receita do item marcado que o material de tras (mais o que espera na esteira) cobre. */
    @Nullable
    private Recipes.Craft craftable(IItemHandler chest, @Nullable ConveyorBlockEntity belt) {
        for (Recipes.Craft c : Recipes.of(level, craft.getItem())) if (gather(c, chest, belt, true)) return c;
        return null;
    }

    /** Junta um de cada ingrediente; {@code test}: so confere. A pilha que espera na esteira conta como um deles. */
    private boolean gather(Recipes.Craft c, IItemHandler chest, @Nullable ConveyorBlockEntity belt, boolean test) {
        int[] taken = new int[chest.getSlots()];
        ConveyorBlockEntity.Load onBelt = null;
        for (Ingredient in : c.needs()) {
            if (onBelt == null && belt != null) {
                onBelt = waiting(belt, in);
                if (onBelt != null) continue;
            }
            int slot = -1;
            for (int i = 0; i < chest.getSlots() && slot < 0; i++)
                if (in.test(chest.getStackInSlot(i)) && chest.extractItem(i, taken[i] + 1, true).getCount() > taken[i]) slot = i;
            if (slot < 0) return false;
            taken[slot]++;
        }
        if (test) return true;
        if (onBelt != null) belt.take(onBelt, 1);
        for (int i = 0; i < taken.length; i++) {
            if (taken[i] == 0) continue;
            ItemStack got = chest.extractItem(i, taken[i], false);
            if (got.hasCraftingRemainingItem()) {                                       // balde vazio volta
                ItemStack rest = got.getCraftingRemainingItem().copyWithCount(got.getCount());
                IItemHandler h = back(rest);
                if (h != null) rest = ItemHandlerHelper.insertItemStacked(h, rest, false);
                if (!rest.isEmpty()) Block.popResource(level, worldPosition, rest);
            }
        }
        return true;
    }

    @Nullable
    private static ConveyorBlockEntity.Load waiting(ConveyorBlockEntity belt, Ingredient in) {
        for (ConveyorBlockEntity.Load a : belt.loads()) if (in.test(a.stack) && a.pos >= .2f && a.pos <= .55f) return a;
        return null;
    }

    /** 0-10 vai atras buscar; 20-50 monta; 50 entrega na frente. */
    private void craft(ServerLevel sl, @Nullable ConveyorBlockEntity belt) {
        IItemHandler chest = chest();
        Recipes.Craft c = chest == null ? null : craftable(chest, belt);
        if (chest == null || c == null && time <= 48) {
            reset();
            return;
        }
        if (time == 10) {
            ItemStack[] first = c.needs().get(0).getItems();
            shown = first.length == 0 ? ItemStack.EMPTY : first[0].copyWithCount(1);
            sync();
        }
        if (time == 24) {
            shown = ItemStack.EMPTY;
            sync();
        }
        if (time > 24 && time < 48) effects(sl);
        if (time == 48) {
            ItemStack made = c.result().copy();
            if (belt != null) {
                boolean fromBelt = c.needs().stream().anyMatch(in -> waiting(belt, in) != null);
                float at = .5f + ConveyorBlockEntity.GAP + .01f;
                if (belt.roomAt(at) && (fromBelt || belt.roomAt(.5f))) {
                    gather(c, chest, belt, false);
                    belt.offer(made, at, 0, false);
                } else time--;                                                          // sem lugar: espera
            } else if (roomFor(null, made)) {
                gather(c, chest, null, false);
                IItemHandler h = into(made);
                ItemStack left = h == null ? made : ItemHandlerHelper.insertItemStacked(h, made, false);
                if (!left.isEmpty()) Block.popResource(level, worldPosition, left);
            } else time--;
            if (time == 48) {
                sound(SoundEvents.EXPERIENCE_ORB_PICKUP, .25f, .6f);
                produced(made.getCount());
                teach(made.getItem(), c.needs().stream().filter(i -> i.getItems().length == 1).map(i -> i.getItems()[0].getItem()).toList());
            }
        }
        if (time >= job.ticks) reset();
    }

    @Nullable
    private static ConveyorBlockEntity.Load base(ConveyorBlockEntity belt, LineRecipes.Step r) {
        for (ConveyorBlockEntity.Load a : belt.loads()) if (a.stack.is(r.baseItem()) && a.pos >= .2f && a.pos <= .55f) return a;
        return null;
    }

    /** 0-10 vai ao bau, pega; 10-20 vira para a esteira; 20-50 trabalha; 50-60 recolhe. */
    private void work(ServerLevel sl, @Nullable ConveyorBlockEntity belt, @Nullable LineRecipes.Step r) {
        if (r == null) {
            reset();
            return;
        }
        if (time == 10) {
            IItemHandler chest = chest();
            if (chest != null) pull(chest, r.partItem(), r.count() - parts.getCount());
            if (parts.getCount() < r.count()) {
                reset();
                return;
            }
            shown = parts.copy();
            sync();
        }
        if (time == 24) {
            shown = ItemStack.EMPTY;
            sync();
        }
        if (time > 24 && time < 48) effects(sl);
        if (time == 48) {
            ConveyorBlockEntity.Load a = belt == null ? null : base(belt, r);
            if (a != null) {
                if (a.stack.getCount() == 1) {
                    belt.swap(a, r.output());
                    parts.shrink(r.count());
                    produced(1);
                } else if (belt.offer(r.output(), .5f + ConveyorBlockEntity.GAP + .01f, 0, false).isEmpty()) {
                    belt.take(a, 1);
                    parts.shrink(r.count());
                    produced(1);
                } else time--;                                                          // sem lugar na frente: espera
                if (time == 48) {
                    sound(SoundEvents.EXPERIENCE_ORB_PICKUP, .25f, .6f);
                    teach(r.resultItem(), List.of(r.baseItem(), r.partItem()));
                }
            }
        }
        if (time >= job.ticks) reset();
    }

    private void effects(ServerLevel sl) {
        BlockPos b = worldPosition.relative(facing());
        double x = b.getX() + .5, y = b.getY() + .62, z = b.getZ() + .5;
        switch (tool()) {
            case WELDER -> {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 4, .08, .02, .08, .25);
                if (time % 4 == 0) sl.sendParticles(ParticleTypes.SMALL_FLAME, x, y, z, 2, .1, .01, .1, .02);
                if (time % 6 == 0) sound(SoundEvents.FIRE_EXTINGUISH, .12f, 2f);
            }
            case PRESS -> {
                if (time % 8 == 0) {
                    sound(SoundEvents.ANVIL_LAND, .18f, 1.5f);
                    sl.sendParticles(ParticleTypes.CRIT, x, y, z, 10, .2, .02, .2, .2);
                }
            }
            default -> {
                if (time % 6 == 0) sound(SoundEvents.TRIPWIRE_CLICK_ON, .4f, 1.6f);
                if (time % 4 == 0) sl.sendParticles(ParticleTypes.WAX_OFF, x, y, z, 2, .2, .05, .2, .5);
            }
        }
    }

    private void feed(@Nullable ConveyorBlockEntity belt) {
        if (time == 10 && held.isEmpty()) {
            IItemHandler chest = chest();
            if (chest != null) for (int i = 0; i < chest.getSlots() && held.isEmpty(); i++)
                if (chest.getStackInSlot(i).is(filter.getItem())) held = chest.extractItem(i, belt != null ? 1 : 8, false);
            if (held.isEmpty()) {
                reset();
                return;
            }
            sync();
        }
        if (time >= 26 && !held.isEmpty()) {
            if (belt != null) {
                if (belt.offer(held, .5f, 0, false).isEmpty()) held = ItemStack.EMPTY;
            } else {
                IItemHandler h = into(held);
                if (h != null) held = ItemHandlerHelper.insertItemStacked(h, held, false);
            }
            sync();
            if (!held.isEmpty()) time = 26;
        }
        if (time >= job.ticks) reset();
    }

    private void unload(@Nullable ConveyorBlockEntity belt) {
        if (time == 10 && held.isEmpty()) {
            if (belt != null) {
                for (ConveyorBlockEntity.Load a : belt.loads())
                    if (a.pos >= .25f) {
                        held = belt.take(a, a.stack.getCount());
                        break;
                    }
            } else {
                IItemHandler h = out();
                ItemStack want = ready(h);
                if (h != null && !want.isEmpty()) for (int i = 0; i < h.getSlots() && held.isEmpty(); i++)
                    if (ItemStack.isSameItemSameTags(h.extractItem(i, 64, true), want)) held = h.extractItem(i, 64, false);
            }
            if (held.isEmpty()) {
                reset();
                return;
            }
            sync();
        }
        if (time >= 26 && !held.isEmpty()) {
            IItemHandler h = back(held);
            if (h != null) held = ItemHandlerHelper.insertItemStacked(h, held, false);
            sync();
            if (!held.isEmpty()) time = 26;                                             // cheio: espera com a peca na garra
        }
        if (time >= job.ticks) reset();
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    private void pull(IItemHandler h, Item item, int want) {
        for (int i = 0; i < h.getSlots() && want > 0; i++) {
            if (!h.getStackInSlot(i).is(item)) continue;
            ItemStack got = h.extractItem(i, want, false);
            if (got.isEmpty()) continue;
            want -= got.getCount();
            if (parts.isEmpty()) parts = got;
            else parts.grow(got.getCount());
        }
    }

    private void sound(SoundEvent s, float volume, float pitch) { level.playSound(null, worldPosition, s, SoundSource.BLOCKS, volume, pitch); }

    private void state(int s) {
        if (state == s) return;
        state = s;
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Energy", energy.getEnergyStored());
        t.putInt("Step", step);
        t.put("Filter", filter.save(new CompoundTag()));
        t.put("Craft", craft.save(new CompoundTag()));
        t.put("Shown", shown.save(new CompoundTag()));
        t.put("Parts", parts.save(new CompoundTag()));
        t.put("Held", held.save(new CompoundTag()));
        t.putBoolean("Pc", pc);
        t.putInt("Speed", speed);
        t.putInt("Thrift", thrift);
        t.putInt("Boost", boost);
        t.putInt("Mind", mind);
        t.putInt("Quota", quota);
        t.putInt("Job", job.ordinal());
        t.putInt("Time", time);
        t.putInt("State", state);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        energy.setStored(t.getInt("Energy"));
        step = t.contains("Step") ? t.getInt("Step") : -1;
        filter = ItemStack.of(t.getCompound("Filter"));
        craft = ItemStack.of(t.getCompound("Craft"));
        shown = ItemStack.of(t.getCompound("Shown"));
        parts = ItemStack.of(t.getCompound("Parts"));
        held = ItemStack.of(t.getCompound("Held"));
        job = Job.values()[Math.floorMod(t.getInt("Job"), Job.values().length)];
        time = t.getInt("Time");
        pc = t.getBoolean("Pc");
        speed = t.getInt("Speed");
        thrift = t.getInt("Thrift");
        boost = t.getInt("Boost");
        mind = t.contains("Mind") ? t.getInt("Mind") : -1;
        quota = t.contains("Quota") ? t.getInt("Quota") : -1;
        state = t.getInt("State");
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(2, 2, 2); }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.ENERGY ? energyCap.cast() : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }
}

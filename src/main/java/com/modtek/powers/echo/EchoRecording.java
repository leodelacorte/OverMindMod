package com.modtek.powers.echo;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * Gravacao de um Eco (Pilar 3): quadros a cada {@value #STEP} ticks (posicao + direcao) e acoes presas a um quadro.
 * Acoes: TAKE/PUT (recipiente), BREAK (quebrar/colher), PLACE (colocar/plantar).
 */
public final class EchoRecording {
    public static final int STEP = 4, MAX_FRAMES = 150;            // 30 s
    public enum Type { TAKE, PUT, BREAK, PLACE }

    public record Frame(float x, float y, float z, float yaw) {}

    public record Action(int frame, Type type, BlockPos pos, Item item, int count) {}

    public final List<Frame> frames = new ArrayList<>();
    public final List<Action> actions = new ArrayList<>();

    public boolean isEmpty() {
        return frames.isEmpty();
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        ListTag f = new ListTag();
        for (Frame fr : frames) {
            CompoundTag c = new CompoundTag();
            c.putFloat("x", fr.x());
            c.putFloat("y", fr.y());
            c.putFloat("z", fr.z());
            c.putFloat("r", fr.yaw());
            f.add(c);
        }
        t.put("F", f);
        ListTag a = new ListTag();
        for (Action ac : actions) {
            CompoundTag c = new CompoundTag();
            c.putInt("f", ac.frame());
            c.putInt("t", ac.type().ordinal());
            c.putLong("p", ac.pos().asLong());
            c.putString("i", String.valueOf(ForgeRegistries.ITEMS.getKey(ac.item())));
            c.putInt("c", ac.count());
            a.add(c);
        }
        t.put("A", a);
        return t;
    }

    public static EchoRecording load(CompoundTag t) {
        EchoRecording r = new EchoRecording();
        for (Tag x : t.getList("F", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            r.frames.add(new Frame(c.getFloat("x"), c.getFloat("y"), c.getFloat("z"), c.getFloat("r")));
        }
        for (Tag x : t.getList("A", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(c.getString("i")));
            r.actions.add(new Action(c.getInt("f"), Type.values()[Math.floorMod(c.getInt("t"), Type.values().length)],
                    BlockPos.of(c.getLong("p")), it == null ? Items.AIR : it, c.getInt("c")));
        }
        return r;
    }
}

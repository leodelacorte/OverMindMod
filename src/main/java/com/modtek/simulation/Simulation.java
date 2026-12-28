package com.modtek.simulation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/**
 * Um projeto da biblioteca de simulacao (Fase 1): {@code data/modtek/simulations/<pasta>/<nome>.json} + {@code .nbt}
 * (formato do Bloco de Estrutura). {@code id} = "pasta/nome". Blocos guardados como paleta + posicoes, sem ar.
 */
public record Simulation(String id, String folder, String name, String description, List<String> tags,
                         List<String> notes, Vec3i size, List<BlockState> palette, List<Block> blocks) {

    public record Block(BlockPos pos, int state) {}

    public BlockState state(Block b) {
        return palette.get(b.state());
    }

    /** Materiais (item do bloco -> quantidade), do maior para o menor. */
    public List<Map.Entry<Item, Integer>> materials() {
        Map<Item, Integer> m = new HashMap<>();
        for (Block b : blocks) {
            ItemStack c = BuildParts.cost(state(b));
            if (!c.isEmpty()) m.merge(c.getItem(), c.getCount(), Integer::sum);
        }
        List<Map.Entry<Item, Integer>> list = new ArrayList<>(m.entrySet());
        list.sort((a, c) -> c.getValue() - a.getValue());
        return list;
    }

    /** Texto usado pela busca tolerante (nome, pasta, id e tags). */
    public String searchText() {
        return (name + " " + folder + " " + id + " " + String.join(" ", tags)).toLowerCase(Locale.ROOT);
    }

    public void write(FriendlyByteBuf b) {
        b.writeUtf(id);
        b.writeUtf(folder);
        b.writeUtf(name);
        b.writeUtf(description);
        b.writeCollection(tags, FriendlyByteBuf::writeUtf);
        b.writeCollection(notes, FriendlyByteBuf::writeUtf);
        b.writeVarInt(size.getX());
        b.writeVarInt(size.getY());
        b.writeVarInt(size.getZ());
        b.writeVarInt(palette.size());
        for (BlockState s : palette) b.writeNbt(NbtUtils.writeBlockState(s));
        b.writeVarInt(blocks.size());
        for (Block bl : blocks) {
            b.writeBlockPos(bl.pos());
            b.writeVarInt(bl.state());
        }
    }

    public static Simulation read(FriendlyByteBuf b) {
        String id = b.readUtf(), folder = b.readUtf(), name = b.readUtf(), desc = b.readUtf();
        List<String> tags = b.readList(FriendlyByteBuf::readUtf), notes = b.readList(FriendlyByteBuf::readUtf);
        Vec3i size = new Vec3i(b.readVarInt(), b.readVarInt(), b.readVarInt());
        int np = b.readVarInt();
        List<BlockState> pal = new ArrayList<>(np);
        for (int i = 0; i < np; i++) {
            CompoundTag t = b.readNbt();
            pal.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), t == null ? new CompoundTag() : t));
        }
        int nb = b.readVarInt();
        List<Block> blocks = new ArrayList<>(nb);
        for (int i = 0; i < nb; i++) blocks.add(new Block(b.readBlockPos(), b.readVarInt()));
        return new Simulation(id, folder, name, desc, tags, notes, size, pal, blocks);
    }

    /** Distancia de edicao (Levenshtein) para a busca com erro de digitacao. */
    public static int levenshtein(String a, String c) {
        int[] prev = new int[c.length() + 1], cur = new int[c.length() + 1];
        for (int j = 0; j <= c.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= c.length(); j++) {
                int cost = a.charAt(i - 1) == c.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[c.length()];
    }

    /** A busca bate se cada palavra digitada estiver contida no texto ou a ate 1-2 letras de alguma palavra dele. */
    public boolean matches(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return true;
        String text = searchText();
        String[] words = text.split("[\\s/_]+");
        for (String w : q.split("\\s+")) {
            if (text.contains(w)) continue;
            int tol = w.length() <= 4 ? 1 : 2;
            boolean ok = false;
            for (String t : words) {
                String cut = t.length() > w.length() ? t.substring(0, w.length()) : t;     // prefixo com erro
                if (levenshtein(w, t) <= tol || levenshtein(w, cut) <= tol) {
                    ok = true;
                    break;
                }
            }
            if (!ok) return false;
        }
        return true;
    }
}

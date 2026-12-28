package com.modtek.ai.bench;

import com.modtek.ai.AiPersonality;
import com.modtek.core.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * O que da para fazer na Bancada Neural. O desenho e o que muda o chip: cada um tem o seu tracado, em linhas quebradas
 * dentro de um quadrado de -1 a 1 (x para a direita, y para o fundo da mesa).
 */
public enum BenchProject {
    ANALYST(AiPersonality.ANALYST, 0x35D6F0,                                        // grafico dentro de um losango
            "0,-.95 .95,0 0,.95 -.95,0 0,-.95", "-.5,-.15 -.2,.2 .1,-.1 .5,.3"),
    ENGINEER(AiPersonality.ENGINEER, 0xFFB347,                                      // porca com a chave no meio
            "-.5,-.86 .5,-.86 .98,0 .5,.86 -.5,.86 -.98,0 -.5,-.86", "-.42,0 0,-.42 .42,0 0,.42 -.42,0"),
    SENTINEL(AiPersonality.SENTINEL, 0xFF5A4A,                                      // olho dentro do escudo
            "0,.95 .8,.62 .8,-.12 0,-.95 -.8,-.12 -.8,.62 0,.95", "-.46,.22 -.16,.46 .16,.46 .46,.22 .16,0 -.16,0 -.46,.22", "0,0 0,-.52"),
    CHAOTIC(AiPersonality.CHAOTIC, 0xB388FF,                                        // raio que se quebra
            "-.15,.98 -.72,.05 -.05,.12 -.35,-.95 .72,.22 .1,.2 .55,.9 -.15,.98", "-.95,-.35 -.55,-.6", ".95,-.2 .5,-.5"),
    COMPANION(AiPersonality.COMPANION, 0x4CE09B,                                    // dois nos presos um ao outro
            "0,-.92 -.9,-.02 -.82,.58 -.38,.8 0,.42 .38,.8 .82,.58 .9,-.02 0,-.92", "-.4,.12 .4,.12"),
    CORE(null, 0xFF5A20,                                                            // espiral que fecha num olho
            "0,.18 -.2,0 0,-.24 .32,-.1 .38,.24 .02,.52 -.42,.38 -.62,-.06 -.36,-.56 .14,-.72 .64,-.5 .92,.04 .74,.62 .2,.95", "-.9,.7 -.62,.9", "-.96,.3 -.96,-.4");

    private static final BenchStep[] CHIP = {BenchStep.CUT, BenchStep.DRAW, BenchStep.ACID, BenchStep.SOLDER, BenchStep.IGNITE},
            MIND = {BenchStep.CUT, BenchStep.DRAW, BenchStep.ACID, BenchStep.BRAIN, BenchStep.NERVES, BenchStep.COOL, BenchStep.IGNITE, BenchStep.WAKE};

    /** Null = o Nucleo de IA. */
    @Nullable
    public final AiPersonality chip;
    public final int color;
    public final List<List<float[]>> lines = new ArrayList<>();

    BenchProject(@Nullable AiPersonality chip, int color, String... paths) {
        this.chip = chip;
        this.color = color;
        for (String p : paths) {
            List<float[]> l = new ArrayList<>();
            for (String q : p.split(" ")) {
                String[] xy = q.split(",");
                l.add(new float[]{Float.parseFloat(xy[0]), Float.parseFloat(xy[1])});
            }
            lines.add(l);
        }
    }

    public BenchStep[] steps() { return chip == null ? MIND : CHIP; }

    /** O que sai da mochila quando a etapa comeca. O acido entra a parte (vale para varios banhos). */
    public List<ItemStack> needs(BenchStep s) {
        boolean core = chip == null;
        return switch (s) {
            case CUT -> List.of(of("silicon_wafer", core ? 2 : 1));
            case DRAW -> List.of(new ItemStack(Items.GOLD_INGOT, core ? 2 : 1));
            case SOLDER -> List.of(of("contact_pin", 2));
            case BRAIN -> List.of(of("cpu_tier1", 1), of("ram_16gb", 1), of("titanium_plate", 4));
            case NERVES -> List.of(of("network_cable", 5));
            case COOL -> List.of(new ItemStack(Items.WATER_BUCKET));
            default -> List.of();
        };
    }

    private static ItemStack of(String id, int n) {
        Item i = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(com.modtek.ModTek.id(id));
        return new ItemStack(i == null ? Items.AIR : i, n);
    }

    public ItemStack result() { return new ItemStack(chip == null ? ModItems.AI_CORE.get() : com.modtek.robotics.AiAndroidEntity.chipItemFor(chip)); }

    public String key() { return "gui.modtek.bench.make." + name().toLowerCase(Locale.ROOT); }

    @Nullable
    public static BenchProject byId(int id) { return id >= 0 && id < values().length ? values()[id] : null; }
}

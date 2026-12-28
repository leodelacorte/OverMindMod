package com.modtek.machines.shaping;

import com.modtek.core.ModRecipes;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * As duas maquinas de conformacao da Era 1 (docs/MAQUINAS_ERA1.md): mesma logica (materia-prima + ferramenta
 * consumivel + perfil escolhido -> peca + subproduto), receitas e numeros diferentes.
 */
public enum ShapingKind {
    /** Torno CNC: bit de usinagem; 16 FE/t minimo (lento), 64 FE/t ideal. Subproduto: Limalha de Metal. */
    LATHE("cnc_lathe", new String[]{"shaft", "bearing", "pin", "bushing", "thread", "housing"}, 64, 16),
    /** Camara de Corte a Arco: eletrodo; 32 FE/t minimo (lento), 128 FE/t ideal. Subproduto: Sucata de Metal. */
    ARC("arc_cutter", new String[]{"strips", "profile", "circuit", "cabinet", "perforated", "backplane"}, 128, 32),
    /** Fase 5, Cimatica: Martelo Ressonante; cristal ressonador; estilhaca minerio em po (2x). Subproduto: cascalho. */
    HAMMER("resonant_hammer", new String[]{"crush"}, 48, 12);

    public final String id;
    public final String[] profiles;
    public final int idealFe, minFe;

    ShapingKind(String id, String[] profiles, int idealFe, int minFe) {
        this.id = id;
        this.profiles = profiles;
        this.idealFe = idealFe;
        this.minFe = minFe;
    }

    public RecipeType<ShapingRecipe> type() {
        return switch (this) {
            case LATHE -> ModRecipes.LATHE_TYPE.get();
            case ARC -> ModRecipes.ARC_TYPE.get();
            case HAMMER -> ModRecipes.HAMMER_TYPE.get();
        };
    }

    public String profile(int index) {
        return profiles[Math.floorMod(index, profiles.length)];
    }
}

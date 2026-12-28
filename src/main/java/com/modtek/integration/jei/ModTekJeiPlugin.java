package com.modtek.integration.jei;

import com.modtek.ModTek;
import com.modtek.core.ModItems;
import com.modtek.core.ModRecipes;
import com.modtek.machines.furnace.InductionRecipe;
import com.modtek.machines.shaping.ShapingKind;
import com.modtek.machines.shaping.ShapingRecipe;
import com.modtek.machines.shaping.ShapingToolItem;
import com.modtek.machines.workbench.AssemblyRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Arrays;
import java.util.List;

/**
 * Integracao com o JEI (opcional: o mod nao depende dele). Categorias: Forno de Inducao, Torno CNC,
 * Corte a Arco e Bancada de Engenharia; cada maquina e o "catalisador" da sua categoria.
 */
@JeiPlugin
public class ModTekJeiPlugin implements IModPlugin {
    static final RecipeType<InductionRecipe> INDUCTION = RecipeType.create(ModTek.MOD_ID, "induction_melting", InductionRecipe.class);
    static final RecipeType<ShapingRecipe> LATHE = RecipeType.create(ModTek.MOD_ID, "lathe", ShapingRecipe.class);
    static final RecipeType<ShapingRecipe> ARC = RecipeType.create(ModTek.MOD_ID, "arc_cutting", ShapingRecipe.class);
    static final RecipeType<ShapingRecipe> HAMMER = RecipeType.create(ModTek.MOD_ID, "resonant_crushing", ShapingRecipe.class);
    static final RecipeType<AssemblyRecipe> ASSEMBLY = RecipeType.create(ModTek.MOD_ID, "assembly", AssemblyRecipe.class);
    static final RecipeType<com.modtek.chemistry.LeachingRecipe> LEACHING = RecipeType.create(ModTek.MOD_ID, "leaching", com.modtek.chemistry.LeachingRecipe.class);
    static final RecipeType<CryoEntry> CRYO = RecipeType.create(ModTek.MOD_ID, "cryo_plant", CryoEntry.class);
    static final RecipeType<AcidEntry> ACID = RecipeType.create(ModTek.MOD_ID, "acid_recycler", AcidEntry.class);
    static final RecipeType<ItemStack> SYNTH = RecipeType.create(ModTek.MOD_ID, "matter_synthesizer", ItemStack.class);
    private static final int TEXT = 0xFF404040;

    record CryoEntry(ItemStack ice, int waterMb, int outMb, int ticks) {}
    record AcidEntry(net.minecraftforge.fluids.FluidStack in, int outMb, int fe, int ticks) {}

    @Override
    public ResourceLocation getPluginUid() {
        return ModTek.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration reg) {
        IGuiHelper g = reg.getJeiHelpers().getGuiHelper();
        reg.addRecipeCategories(new InductionCategory(g), new ShapingCategory(g, ShapingKind.LATHE, LATHE),
                new ShapingCategory(g, ShapingKind.ARC, ARC), new ShapingCategory(g, ShapingKind.HAMMER, HAMMER),
                new AssemblyCategory(g), new LeachingCategory(g),
                new CryoCategory(g), new AcidCategory(g), new SynthCategory(g));
    }

    @Override
    public void registerRecipes(IRecipeRegistration reg) {
        var rm = Minecraft.getInstance().level.getRecipeManager();
        for (var p : com.modtek.ai.bench.BenchProject.values()) {                       // feitos a mao: sem grade, entao vira uma pagina de texto
            var all = Component.empty();
            for (var s : p.steps()) {
                for (ItemStack n : p.needs(s)) all.append("\n- " + n.getCount() + "x ").append(n.getHoverName());
                if (s == com.modtek.ai.bench.BenchStep.ACID) all.append("\n- 1x ").append(new ItemStack(com.modtek.core.ModFluids.INDUSTRIAL_ACID_BUCKET.get()).getHoverName());
            }
            reg.addIngredientInfo(p.result(), VanillaTypes.ITEM_STACK, Component.translatable("ai.modtek.recipe.bench", p.result().getHoverName(), all));
        }
        reg.addRecipes(INDUCTION, rm.getAllRecipesFor(ModRecipes.INDUCTION_TYPE.get()));
        reg.addRecipes(LATHE, rm.getAllRecipesFor(ModRecipes.LATHE_TYPE.get()));
        reg.addRecipes(ARC, rm.getAllRecipesFor(ModRecipes.ARC_TYPE.get()));
        reg.addRecipes(HAMMER, rm.getAllRecipesFor(ModRecipes.HAMMER_TYPE.get()));
        reg.addRecipes(LEACHING, rm.getAllRecipesFor(ModRecipes.LEACHING_TYPE.get()));
        reg.addRecipes(ASSEMBLY, rm.getAllRecipesFor(ModRecipes.ASSEMBLY_TYPE.get()));
        reg.addRecipes(CRYO, List.of(
                new CryoEntry(new ItemStack(net.minecraft.world.item.Items.BLUE_ICE), 1000, 2000, 16),
                new CryoEntry(new ItemStack(net.minecraft.world.item.Items.PACKED_ICE), 1000, 1000, 20),
                new CryoEntry(new ItemStack(net.minecraft.world.item.Items.ICE), 500, 500, 20),
                new CryoEntry(new ItemStack(net.minecraft.world.item.Items.SNOW_BLOCK), 250, 250, 20)
        ));
        reg.addRecipes(ACID, List.of(
                new AcidEntry(new net.minecraftforge.fluids.FluidStack(com.modtek.core.ModFluids.SPENT_ACID.get(), 1000), 950, 15_000, 15),
                new AcidEntry(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), 250, 60_000, 40)
        ));
        List<ItemStack> reps = ForgeRegistries.ITEMS.getValues().stream()
                .map(ItemStack::new)
                .filter(com.modtek.endgame.MatterSynthesizerBlockEntity::isReplicable)
                .toList();
        reg.addRecipes(SYNTH, reps);
    }

    /** A lista de montagens fica fora da janela da Bancada: o JEI nao desenha por cima dela. */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration reg) {
        reg.addGuiContainerHandler(com.modtek.machines.workbench.client.WorkbenchScreen.class, new mezz.jei.api.gui.handlers.IGuiContainerHandler<>() {
            @Override
            public List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(com.modtek.machines.workbench.client.WorkbenchScreen s) {
                return List.of(s.listArea());
            }
        });
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        reg.addRecipeCatalyst(new ItemStack(ModItems.INDUCTION_FURNACE.get()), INDUCTION);
        reg.addRecipeCatalyst(new ItemStack(ModItems.CNC_LATHE.get()), LATHE);
        reg.addRecipeCatalyst(new ItemStack(ModItems.ARC_CUTTER.get()), ARC);
        reg.addRecipeCatalyst(new ItemStack(ModItems.RESONANT_HAMMER.get()), HAMMER);
        reg.addRecipeCatalyst(new ItemStack(ModItems.LEACHING_VAT.get()), LEACHING);
        reg.addRecipeCatalyst(new ItemStack(ModItems.ENGINEERING_WORKBENCH.get()), ASSEMBLY);
        reg.addRecipeCatalyst(new ItemStack(ModItems.CRYO_PLANT.get()), CRYO);
        reg.addRecipeCatalyst(new ItemStack(ModItems.ACID_RECYCLER.get()), ACID);
        reg.addRecipeCatalyst(new ItemStack(ModItems.MATTER_SYNTHESIZER.get()), SYNTH);
    }

    static void text(GuiGraphics g, Component c, int x, int y) {
        g.drawString(Minecraft.getInstance().font, c, x, y, TEXT, false);
    }

    static Ingredient counted(Ingredient in, int count) {
        return Ingredient.of(Arrays.stream(in.getItems()).map(s -> s.copyWithCount(count)));
    }

    // ------------------------------------------------------------------ Forno de Inducao
    static class InductionCategory implements IRecipeCategory<InductionRecipe> {
        private final IGuiHelper g;
        private final IDrawable icon;

        InductionCategory(IGuiHelper g) {
            this.g = g;
            this.icon = g.createDrawableItemStack(new ItemStack(ModItems.INDUCTION_FURNACE.get()));
        }

        public RecipeType<InductionRecipe> getRecipeType() { return INDUCTION; }
        public Component getTitle() { return Component.translatable("block.modtek.induction_furnace"); }
        public IDrawable getIcon() { return icon; }
        public int getWidth() { return 150; }
        public int getHeight() { return 54; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, InductionRecipe r, IFocusGroup f) {
            for (int i = 0; i < r.inputs().size(); i++) {
                var in = r.inputs().get(i);
                b.addSlot(RecipeIngredientRole.INPUT, 1 + i * 19, 1).setBackground(g.getSlotDrawable(), -1, -1)
                        .addIngredients(counted(in.ingredient(), in.count()));
            }
            if (r.needsMold()) {
                b.addSlot(RecipeIngredientRole.CATALYST, 48, 1).setBackground(g.getSlotDrawable(), -1, -1)
                        .addItemStack(new ItemStack(ModItems.INGOT_MOLD.get()));
            }
            b.addSlot(RecipeIngredientRole.OUTPUT, 128, 1).setBackground(g.getSlotDrawable(), -1, -1).addItemStack(r.result());
        }

        @Override
        public void draw(InductionRecipe r, IRecipeSlotsView v, GuiGraphics gg, double mx, double my) {
            text(gg, Component.literal("→"), 106, 5);
            text(gg, Component.translatable("jei.modtek.temperature", r.temperature()), 1, 24);
            text(gg, Component.translatable("jei.modtek.time_power", r.ticks(false) / 20, r.power()), 1, 36);
        }
    }

    // ------------------------------------------------------------------ Torno CNC / Corte a Arco
    static class ShapingCategory implements IRecipeCategory<ShapingRecipe> {
        private final IGuiHelper g;
        private final ShapingKind kind;
        private final RecipeType<ShapingRecipe> type;
        private final IDrawable icon;

        ShapingCategory(IGuiHelper g, ShapingKind kind, RecipeType<ShapingRecipe> type) {
            this.g = g;
            this.kind = kind;
            this.type = type;
            this.icon = g.createDrawableItemStack(new ItemStack(switch (kind) {
                case LATHE -> ModItems.CNC_LATHE.get();
                case ARC -> ModItems.ARC_CUTTER.get();
                case HAMMER -> ModItems.RESONANT_HAMMER.get();
            }));
        }

        public RecipeType<ShapingRecipe> getRecipeType() { return type; }
        public Component getTitle() { return Component.translatable("block.modtek." + kind.id); }
        public IDrawable getIcon() { return icon; }
        public int getWidth() { return 150; }
        public int getHeight() { return 54; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, ShapingRecipe r, IFocusGroup f) {
            b.addSlot(RecipeIngredientRole.INPUT, 1, 1).setBackground(g.getSlotDrawable(), -1, -1).addIngredients(counted(r.input(), r.count()));
            List<ItemStack> tools = ForgeRegistries.ITEMS.getValues().stream()
                    .filter(i -> i instanceof ShapingToolItem t && t.kind == kind && t.tier >= r.tier())
                    .map(ItemStack::new).toList();
            b.addSlot(RecipeIngredientRole.CATALYST, 20, 1).setBackground(g.getSlotDrawable(), -1, -1).addItemStacks(tools);
            b.addSlot(RecipeIngredientRole.OUTPUT, 110, 1).setBackground(g.getSlotDrawable(), -1, -1).addItemStack(r.result());
            if (!r.byproduct().isEmpty()) {
                b.addSlot(RecipeIngredientRole.OUTPUT, 130, 1).setBackground(g.getSlotDrawable(), -1, -1).addItemStack(r.byproduct());
            }
        }

        @Override
        public void draw(ShapingRecipe r, IRecipeSlotsView v, GuiGraphics gg, double mx, double my) {
            text(gg, Component.literal("→"), 90, 5);
            if (!r.byproduct().isEmpty()) text(gg, Component.literal(Math.round(r.chance() * 100) + "%"), 131, 20);
            text(gg, Component.translatable("jei.modtek.profile", Component.translatable("gui.modtek.profile." + kind.id + "." + r.profile())), 1, 24);
            text(gg, Component.translatable("jei.modtek.tier_time", r.tier(), r.ticks() / 20, kind.idealFe), 1, 36);
        }
    }

    // ------------------------------------------------------------------ Bancada de Engenharia
    static class AssemblyCategory implements IRecipeCategory<AssemblyRecipe> {
        private final IGuiHelper g;
        private final IDrawable icon;

        AssemblyCategory(IGuiHelper g) {
            this.g = g;
            this.icon = g.createDrawableItemStack(new ItemStack(ModItems.ENGINEERING_WORKBENCH.get()));
        }

        public RecipeType<AssemblyRecipe> getRecipeType() { return ASSEMBLY; }
        public Component getTitle() { return Component.translatable("block.modtek.engineering_workbench"); }
        public IDrawable getIcon() { return icon; }
        public int getWidth() { return 116; }
        public int getHeight() { return 56; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, AssemblyRecipe r, IFocusGroup f) {
            int w = r.getWidth();
            List<Ingredient> ings = r.getIngredients();
            for (int i = 0; i < 9; i++) {
                int col = i % 3, row = i / 3;
                var slot = b.addSlot(RecipeIngredientRole.INPUT, 1 + col * 18, 1 + row * 18).setBackground(g.getSlotDrawable(), -1, -1);
                if (col < w && row < r.getHeight()) slot.addIngredients(ings.get(col + row * w));
            }
            b.addSlot(RecipeIngredientRole.OUTPUT, 95, 19).setBackground(g.getSlotDrawable(), -1, -1).addItemStack(r.getResultItem(null));
        }

        @Override
        public void draw(AssemblyRecipe r, IRecipeSlotsView v, GuiGraphics gg, double mx, double my) {
            text(gg, Component.literal("→"), 72, 23);
        }
    }

    // ------------------------------------------------------------------ Lixiviadora
    static class LeachingCategory implements IRecipeCategory<com.modtek.chemistry.LeachingRecipe> {
        private final IGuiHelper g;
        private final IDrawable icon;

        LeachingCategory(IGuiHelper g) {
            this.g = g;
            this.icon = g.createDrawableItemStack(new ItemStack(ModItems.LEACHING_VAT.get()));
        }

        public RecipeType<com.modtek.chemistry.LeachingRecipe> getRecipeType() { return LEACHING; }
        public Component getTitle() { return Component.translatable("block.modtek.leaching_vat"); }
        public IDrawable getIcon() { return icon; }
        public int getWidth() { return 150; }
        public int getHeight() { return 36; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, com.modtek.chemistry.LeachingRecipe r, IFocusGroup f) {
            b.addSlot(RecipeIngredientRole.INPUT, 1, 1).setBackground(g.getSlotDrawable(), -1, -1).addIngredients(r.input());
            b.addSlot(RecipeIngredientRole.OUTPUT, 110, 1).setBackground(g.getSlotDrawable(), -1, -1).addItemStack(r.result());
        }

        @Override
        public void draw(com.modtek.chemistry.LeachingRecipe r, IRecipeSlotsView v, GuiGraphics gg, double mx, double my) {
            text(gg, Component.literal("→"), 60, 5);
            text(gg, Component.translatable("jei.modtek.acid", r.acid()), 1, 24);
        }
    }

    // ------------------------------------------------------------------ Planta Criogenica
    static class CryoCategory implements IRecipeCategory<CryoEntry> {
        private final IGuiHelper g;
        private final IDrawable icon;

        CryoCategory(IGuiHelper g) {
            this.g = g;
            this.icon = g.createDrawableItemStack(new ItemStack(ModItems.CRYO_PLANT.get()));
        }

        public RecipeType<CryoEntry> getRecipeType() { return CRYO; }
        public Component getTitle() { return Component.translatable("block.modtek.cryo_plant"); }
        public IDrawable getIcon() { return icon; }
        public int getWidth() { return 150; }
        public int getHeight() { return 40; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, CryoEntry r, IFocusGroup f) {
            b.addSlot(RecipeIngredientRole.INPUT, 1, 1).setBackground(g.getSlotDrawable(), -1, -1).addItemStack(r.ice());
            b.addSlot(RecipeIngredientRole.INPUT, 21, 1).setBackground(g.getSlotDrawable(), -1, -1)
                    .addIngredient(mezz.jei.api.forge.ForgeTypes.FLUID_STACK,
                            new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, r.waterMb()));
            b.addSlot(RecipeIngredientRole.OUTPUT, 112, 1).setBackground(g.getSlotDrawable(), -1, -1)
                    .addIngredient(mezz.jei.api.forge.ForgeTypes.FLUID_STACK,
                            new net.minecraftforge.fluids.FluidStack(com.modtek.core.ModFluids.CRYO_COOLANT.get(), r.outMb()));
        }

        @Override
        public void draw(CryoEntry r, IRecipeSlotsView v, GuiGraphics gg, double mx, double my) {
            text(gg, Component.literal("→"), 70, 5);
            text(gg, Component.literal(r.outMb() + " mB (4 K) · 50 kFE · " + r.ticks() + "t"), 1, 24);
        }
    }

    // ------------------------------------------------------------------ Reciclador Quimico
    static class AcidCategory implements IRecipeCategory<AcidEntry> {
        private final IGuiHelper g;
        private final IDrawable icon;

        AcidCategory(IGuiHelper g) {
            this.g = g;
            this.icon = g.createDrawableItemStack(new ItemStack(ModItems.ACID_RECYCLER.get()));
        }

        public RecipeType<AcidEntry> getRecipeType() { return ACID; }
        public Component getTitle() { return Component.translatable("block.modtek.acid_recycler"); }
        public IDrawable getIcon() { return icon; }
        public int getWidth() { return 150; }
        public int getHeight() { return 40; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, AcidEntry r, IFocusGroup f) {
            b.addSlot(RecipeIngredientRole.INPUT, 1, 1).setBackground(g.getSlotDrawable(), -1, -1)
                    .addIngredient(mezz.jei.api.forge.ForgeTypes.FLUID_STACK, r.in());
            b.addSlot(RecipeIngredientRole.OUTPUT, 112, 1).setBackground(g.getSlotDrawable(), -1, -1)
                    .addIngredient(mezz.jei.api.forge.ForgeTypes.FLUID_STACK,
                            new net.minecraftforge.fluids.FluidStack(com.modtek.core.ModFluids.INDUSTRIAL_ACID.get(), r.outMb()));
        }

        @Override
        public void draw(AcidEntry r, IRecipeSlotsView v, GuiGraphics gg, double mx, double my) {
            text(gg, Component.literal("→"), 60, 5);
            text(gg, Component.literal(r.outMb() + " mB · " + (r.fe() / 1000) + " kFE · " + r.ticks() + "t"), 1, 24);
        }
    }

    // ------------------------------------------------------------------ Sintetizador de Materia
    static class SynthCategory implements IRecipeCategory<ItemStack> {
        private final IGuiHelper g;
        private final IDrawable icon;

        SynthCategory(IGuiHelper g) {
            this.g = g;
            this.icon = g.createDrawableItemStack(new ItemStack(ModItems.MATTER_SYNTHESIZER.get()));
        }

        public RecipeType<ItemStack> getRecipeType() { return SYNTH; }
        public Component getTitle() { return Component.translatable("block.modtek.matter_synthesizer"); }
        public IDrawable getIcon() { return icon; }
        public int getWidth() { return 150; }
        public int getHeight() { return 40; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, ItemStack r, IFocusGroup f) {
            b.addSlot(RecipeIngredientRole.CATALYST, 1, 1).setBackground(g.getSlotDrawable(), -1, -1).addItemStack(r);
            b.addSlot(RecipeIngredientRole.INPUT, 21, 1).setBackground(g.getSlotDrawable(), -1, -1)
                    .addItemStack(new ItemStack(ModItems.EXOTIC_ISOTOPE.get()));
            b.addSlot(RecipeIngredientRole.OUTPUT, 112, 1).setBackground(g.getSlotDrawable(), -1, -1).addItemStack(r);
        }

        @Override
        public void draw(ItemStack r, IRecipeSlotsView v, GuiGraphics gg, double mx, double my) {
            text(gg, Component.literal("→"), 70, 5);
            text(gg, Component.literal("50 MFE (500 kFE/t × 5s)"), 1, 24);
        }
    }
}

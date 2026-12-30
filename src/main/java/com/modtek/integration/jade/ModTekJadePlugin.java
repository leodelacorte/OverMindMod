package com.modtek.integration.jade;

import com.modtek.ModTek;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.MultiCellBlock;
import com.modtek.core.machine.Explains;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.modtek.machines.MonitoredPlant;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.surgery.Docking;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.registries.ForgeRegistries;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;
import java.util.List;

/** Jade (opcional): olhar para uma maquina diz se ela trabalha, por que parou, quanto gera e quem esta ajudando. */
@WailaPlugin
public final class ModTekJadePlugin implements IWailaPlugin {
    private static final String LINES = "ModTek";

    @Override
    public void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Machines.IT, BlockEntity.class);
        r.registerEntityDataProvider(Bodies.IT, AiAndroidEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Machines.IT, Block.class);
        r.registerEntityComponent(Bodies.IT, AiAndroidEntity.class);
    }

    private static MutableComponent line(String key, ChatFormatting color, Object... args) { return Component.translatable("jade.modtek." + key, args).withStyle(color); }

    /** O que dizer desta maquina. Fica aqui, e nao na tela, para os testes conferirem. */
    public static List<Component> describe(BlockEntity be) {
        List<Component> out = new ArrayList<>();
        if (be.getLevel() != null && be.getBlockState().getBlock() instanceof MultiCellBlock m) {
            BlockEntity main = be.getLevel().getBlockEntity(m.masterPos(be.getBlockState(), be.getBlockPos()));
            if (main != null) be = main;
        }
        if (be instanceof MonitoredPlant plant) {
            String issue = plant.plantIssue();
            if (plant.plantOutput() > 0) out.add(line("output", ChatFormatting.GOLD, String.format("%,d", Math.round(plant.plantOutput()))));
            if (!issue.isEmpty()) out.add(Component.translatable("ai.modtek.cause." + issue).withStyle(issue.equals("off") ? ChatFormatting.GRAY : ChatFormatting.RED));
        } else if (be instanceof Explains e) {
            Component why = e.whyStopped();
            out.add(why == null ? line("working", ChatFormatting.GREEN) : why.copy().withStyle(e.resting() ? ChatFormatting.GRAY : ChatFormatting.RED));
            if (e.perMinute() >= 0) out.add(line("per_minute", ChatFormatting.AQUA, e.perMinute()));
        } else if (be instanceof DatacenterRackBlockEntity rack) {
            out.add(line("rack", rack.isThrottling() ? ChatFormatting.RED : ChatFormatting.AQUA, Math.round(rack.temperature())));
        } else if (be instanceof AiTerminalBlockEntity t && !t.networkName().isBlank()) out.add(line("network", ChatFormatting.AQUA, t.networkName()));
        float help = Docking.boost(be);
        if (help > 1) out.add(line("helped", ChatFormatting.AQUA, Math.round((help - 1) * 100)));
        return out;
    }

    private static void write(CompoundTag to, List<Component> lines) {
        ListTag l = new ListTag();
        for (Component c : lines) l.add(StringTag.valueOf(Component.Serializer.toJson(c)));
        if (!l.isEmpty()) to.put(LINES, l);
    }

    private static void show(ITooltip tip, CompoundTag data) {
        for (Tag t : data.getList(LINES, Tag.TAG_STRING)) {
            Component c = Component.Serializer.fromJson(t.getAsString());
            if (c != null) tip.add(c);
        }
    }

    private enum Machines implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        IT;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor a) {
            ResourceLocation id = ForgeRegistries.BLOCKS.getKey(a.getBlock());
            if (id != null && id.getNamespace().equals(ModTek.MOD_ID)) write(data, describe(a.getBlockEntity()));
        }

        @Override
        public void appendTooltip(ITooltip tip, BlockAccessor a, IPluginConfig config) { show(tip, a.getServerData()); }

        @Override
        public ResourceLocation getUid() { return new ResourceLocation(ModTek.MOD_ID, "machines"); }
    }

    private enum Bodies implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
        IT;

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor a) {
            if (a.getEntity() instanceof AiAndroidEntity b) write(data, List.of(line("body", ChatFormatting.AQUA, b.aiVersion(), b.skillLevel(), Math.round(100f * b.energy() / Math.max(1, b.maxEnergy())))));
        }

        @Override
        public void appendTooltip(ITooltip tip, EntityAccessor a, IPluginConfig config) { show(tip, a.getServerData()); }

        @Override
        public ResourceLocation getUid() { return new ResourceLocation(ModTek.MOD_ID, "bodies"); }
    }
}

package com.modtek.core.machine;

import com.modtek.core.ModConfig;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Pergunta aos mods de protecao de terreno (eventos do Forge) se a maquina pode mexer num bloco, em nome de quem a
 * colocou. Sem mod de protecao a resposta e sempre sim.
 */
public final class Protection {
    private static final UUID NOBODY = UUID.fromString("6d6f6474-656b-4000-8000-6d616368696e");

    private Protection() {}

    private static FakePlayer actor(ServerLevel level, @Nullable UUID owner) {
        return FakePlayerFactory.get(level, new GameProfile(owner == null ? NOBODY : owner, "[OverMind]"));
    }

    public static boolean canBreak(ServerLevel level, BlockPos pos, BlockState state, @Nullable UUID owner) {
        if (!ModConfig.RESPECT_CLAIMS.get()) return true;
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, actor(level, owner)));
    }

    public static boolean canPlace(ServerLevel level, BlockPos pos, @Nullable UUID owner) {
        if (!ModConfig.RESPECT_CLAIMS.get()) return true;
        return !ForgeEventFactory.onBlockPlace(actor(level, owner), BlockSnapshot.create(level.dimension(), level, pos), Direction.UP);
    }
}

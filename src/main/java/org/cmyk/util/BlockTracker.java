package org.cmyk.util;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.player.Player;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BlockTracker {
    private static final Map<UUID, Block> PLAYER_TARGET_BLOCK = new ConcurrentHashMap<>();

    public static void setTargetBlock(Player player, Block block) {
        PLAYER_TARGET_BLOCK.put(player.getUUID(), block);
    }

    public static Block getTargetBlock(Player player) {
        return PLAYER_TARGET_BLOCK.get(player.getUUID());
    }

    public static void clearTargetBlock(Player player) {
        PLAYER_TARGET_BLOCK.remove(player.getUUID());
    }
}
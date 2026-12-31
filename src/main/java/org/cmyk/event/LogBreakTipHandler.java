package org.cmyk.event;

import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import org.cmyk.compat.auratip.AuraTipCompat;
import org.cmyk.config.CommonConfig;
import org.cmyk.config.TetraToolConfig;

/**
 * 未获得任意原木前，玩家尝试用不满足条件的工具破坏原木时弹出 AuraTip 小贴士。
 */
public class LogBreakTipHandler {
    private static final ResourceLocation OBTAIN_LOG_ADVANCEMENT = new ResourceLocation("cmyk", "obtain_log");

    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!CommonConfig.ENABLE_DURABILITY.get() || !CommonConfig.ENABLE_TETRA_TOOL_CHECK.get()) return;

        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!state.is(BlockTags.LOGS)) return;
        if (hasObtainedLog(player)) return;

        Block block = state.getBlock();
        ResourceLocation dimension = event.getLevel().dimension().location();
        float hardness = state.getDestroySpeed(event.getLevel(), event.getPos());
        TetraToolConfig.Requirement requirement = TetraToolConfig.getRequirement(block, dimension, hardness);
        if (requirement == null) return;

        if (TetraToolCheckHandler.check(player, player.getMainHandItem(), block, state, requirement) == null) {
            return;
        }

        if (ModList.get().isLoaded("auratip")) {
            AuraTipCompat.triggerTip(player);
        }
    }

    private boolean hasObtainedLog(ServerPlayer player) {
        Advancement advancement = player.getServer().getAdvancements().getAdvancement(OBTAIN_LOG_ADVANCEMENT);
        if (advancement == null) return false;
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }
}

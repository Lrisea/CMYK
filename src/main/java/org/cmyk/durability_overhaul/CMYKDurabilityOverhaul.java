package org.cmyk.durability_overhaul;

import com.mojang.logging.LogUtils;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.cmyk.util.BlockTracker;
import org.cmyk.config.BlockDurabilityConfig;
import org.cmyk.config.FoodConfig;
import org.cmyk.event.FoodEventHandler;
import org.cmyk.config.CommonConfig;
import org.cmyk.config.TetraToolConfig;
import org.cmyk.event.TetraToolCheckHandler;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraft.network.chat.Component;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// The value here should match an entry in the META-INF/mods.toml file
@Mod("cmyk")
public class CMYKDurabilityOverhaul {
    public static final String MODID = "cmyk";
    // Directly reference a slf4j logger
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long DENY_MESSAGE_COOLDOWN_MS = 2000;
    private static final Map<UUID, Long> lastDenyMessageTime = new ConcurrentHashMap<>();

    public CMYKDurabilityOverhaul() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
    
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);
    
        // Register ourselves for server and other game events we are interested in
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new FoodEventHandler());
        TetraToolConfig.loadConfig();

        // Register Forge COMMON config (generates toml in config/cmyk/common.toml)
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC, "cmyk/common.toml");
    }
    
    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("HELLO FROM COMMON SETUP");
        LOGGER.info("CMYK Durability Overhaul mod initialized");
        FoodConfig.loadConfig();
        BlockDurabilityConfig.loadConfig();
    }
    
    // 检查工具是否在黑名单中
    public static boolean isToolBlacklisted(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return BlockDurabilityConfig.isToolBlacklisted(stack.getItem());
    }

    private boolean canApplyDurabilitySystem(BlockState blockState, BlockPos pos, Player player) {
        float hardness = blockState.getDestroySpeed(player.level(), pos);
        if (hardness <= 0) return false;

        ItemStack heldItem = player.getMainHandItem();
        if (isToolBlacklisted(heldItem)) return false;
        if (!heldItem.isDamageableItem()) return false;

        return true;
    }

    @SubscribeEvent
    public void onBlockBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (!CommonConfig.ENABLE_DURABILITY.get()) return;

        Player player = event.getEntity();
        Optional<BlockPos> optionalPos = event.getPosition();
        if (!optionalPos.isPresent()) return;

        BlockPos pos = optionalPos.get();
        BlockState blockState = player.level().getBlockState(pos);
        Block brokenBlock = blockState.getBlock();
        ItemStack heldItem = player.getMainHandItem();

        if (CommonConfig.ENABLE_TETRA_TOOL_CHECK.get()) {
            ResourceLocation dimension = player.level().dimension().location();
            TetraToolConfig.Requirement req = TetraToolConfig.getRequirement(brokenBlock, dimension);
            if (req != null) {
                Component denyMsg = TetraToolCheckHandler.check(
                        player, heldItem, brokenBlock, blockState, req);
                if (denyMsg != null) {
                    event.setNewSpeed(0);
                    return;
                }
            }
        }

        if (!canApplyDurabilitySystem(blockState, pos, player)) return;

        int currentDurability = heldItem.getMaxDamage() - heldItem.getDamageValue();
        int requiredDurability = BlockDurabilityConfig.getDurabilityCost(brokenBlock);

        if (currentDurability < requiredDurability) {
            event.setNewSpeed(0);
        }
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!CommonConfig.ENABLE_DURABILITY.get()) return;

        Player player = event.getPlayer();
        BlockState blockState = event.getState();

        if (!canApplyDurabilitySystem(blockState, event.getPos(), player)) return;

        BlockTracker.setTargetBlock(player, blockState.getBlock());
    }

    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!CommonConfig.ENABLE_DURABILITY.get() || !CommonConfig.ENABLE_TETRA_TOOL_CHECK.get()) return;

        Player player = event.getEntity();
        if (player.level().isClientSide()) return;

        BlockPos pos = event.getPos();
        BlockState blockState = player.level().getBlockState(pos);
        Block block = blockState.getBlock();

        TetraToolConfig.Requirement req = TetraToolConfig.getRequirement(block, player.level().dimension().location());
        if (req == null) return;
        ItemStack heldItem = player.getMainHandItem();
        Component denyMsg = TetraToolCheckHandler.check(player, heldItem, block, blockState, req);
        if (denyMsg == null) return;

        long now = System.currentTimeMillis();
        UUID playerId = player.getUUID();
        Long lastTime = lastDenyMessageTime.get(playerId);
        if (lastTime != null && now - lastTime < DENY_MESSAGE_COOLDOWN_MS) return;

        lastDenyMessageTime.put(playerId, now);
        player.displayClientMessage(denyMsg, true);
    }
    
    // You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            // Some client setup code
            LOGGER.info("HELLO FROM CLIENT SETUP");
        }
    }

    // 玩家退出时清理 BlockTracker 残留数据
    @SubscribeEvent
    public void onResourceReload(AddReloadListenerEvent event) {
        TetraToolConfig.reloadFromFile();
        BlockDurabilityConfig.reloadFromFile();
        FoodConfig.reloadFromFile();
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        BlockTracker.clearTargetBlock(event.getEntity());
        lastDenyMessageTime.remove(event.getEntity().getUUID());
    }

}

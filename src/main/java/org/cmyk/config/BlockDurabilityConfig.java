package org.cmyk.config;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class BlockDurabilityConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Path CONFIG_PATH = FMLPaths.CONFIGDIR.get().resolve("cmyk/customs/durability_costs.toml");
    private static final Map<String, Integer> blockCosts = new HashMap<>();
    private static final Map<TagKey<Block>, Integer> tagCosts = new LinkedHashMap<>();
    private static final Set<String> toolBlacklist = new HashSet<>();
    private static final Set<Item> toolBlacklistItems = ConcurrentHashMap.newKeySet();
    private static final Map<Block, Integer> costCache = new ConcurrentHashMap<>();
    private static volatile int defaultCost = 10;

    public static void loadConfig() {
        reloadFromFile();
    }

    public static void reloadFromFile() {
        costCache.clear();
        if (!Files.exists(CONFIG_PATH)) {
            try {
                Files.createDirectories(CONFIG_PATH.getParent());
                writeDefaultConfig();
            } catch (IOException e) {
                LOGGER.error("Failed to create durability config: {}", e.getMessage());
                resetToDefaults();
                return;
            }
        }

        try (CommentedFileConfig cfg = CommentedFileConfig.of(CONFIG_PATH)) {
            cfg.load();
            defaultCost = cfg.<Number>getOptional("defaultCost").map(Number::intValue).orElse(10);

            toolBlacklist.clear();
            toolBlacklistItems.clear();
            if (cfg.contains("toolBlacklist")) {
                @SuppressWarnings("unchecked")
                List<String> list = (List<String>) cfg.get("toolBlacklist");
                if (list != null) {
                    toolBlacklist.addAll(list);
                    resolveBlacklistItems(list);
                }
            }

            blockCosts.clear();
            if (cfg.contains("blockCosts")) {
                @SuppressWarnings("unchecked")
                List<String> list = (List<String>) cfg.get("blockCosts");
                if (list != null) parseBlockCosts(list);
            }

            tagCosts.clear();
            if (cfg.contains("tagCosts")) {
                @SuppressWarnings("unchecked")
                List<String> list = (List<String>) cfg.get("tagCosts");
                if (list != null) parseTagCosts(list);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load durability config: {}", e.getMessage());
            resetToDefaults();
        }
    }

    private static void resetToDefaults() {
        defaultCost = 10;
        blockCosts.clear();
        tagCosts.clear();
        toolBlacklist.clear();
        toolBlacklistItems.clear();
        costCache.clear();
    }

    private static void resolveBlacklistItems(List<String> ids) {
        for (String id : ids) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null) continue;
            Item item = ForgeRegistries.ITEMS.getValue(rl);
            if (item != null) {
                toolBlacklistItems.add(item);
            }
        }
    }

    private static void parseBlockCosts(List<String> entries) {
        for (String entry : entries) {
            String[] parts = entry.split("=", 2);
            if (parts.length == 2) {
                try {
                    blockCosts.put(parts[0], Integer.parseInt(parts[1]));
                } catch (NumberFormatException ignored) {}
            }
        }
    }

    private static void parseTagCosts(List<String> entries) {
        for (String entry : entries) {
            String[] parts = entry.split("=", 2);
            if (parts.length == 2) {
                try {
                    int cost = Integer.parseInt(parts[1]);
                    ResourceLocation rl = ResourceLocation.tryParse(parts[0]);
                    if (rl != null) tagCosts.put(BlockTags.create(rl), cost);
                } catch (NumberFormatException ignored) {}
            }
        }
    }

    private static void writeDefaultConfig() {
        String defaultToml = """
            # 工具耐久消耗配置
            # 挖掘方块时工具将额外消耗耐久，剩余耐久不足时按剩余耐久扣除并在耗尽后损坏
            #
            # defaultCost   = 默认耐久消耗，未在下方单独配置的方块使用此值
            # toolBlacklist = 工具黑名单，列表中的物品不受耐久系统影响
            # blockCosts    = 方块耐久消耗（精确匹配），格式: ["modid:block_id=消耗值"]
            # tagCosts      = 标签耐久消耗（标签匹配），格式: ["modid:tag=消耗值"]
            #                 优先级: blockCosts > tagCosts > defaultCost
            #                 多个标签同时匹配时按列表从上到下优先，请将更具体的标签放在前面

            defaultCost = 10

            toolBlacklist = [
                "minecraft:fishing_rod",
                "minecraft:carrot_on_a_stick",
                "minecraft:warped_fungus_on_a_stick",
                "apotheosis:potion_charm"
            ]

            blockCosts = [
                "minecraft:coal_ore=20",
                "minecraft:deepslate_coal_ore=50",
                "minecraft:iron_ore=70",
                "minecraft:deepslate_iron_ore=140",
                "minecraft:zinc_ore=60",
                "minecraft:deepslate_zinc_ore=150",
                "minecraft:copper_ore=50",
                "minecraft:deepslate_copper_ore=100",
                "minecraft:gold_ore=100",
                "minecraft:deepslate_gold_ore=200",
                "minecraft:lapis_ore=80",
                "minecraft:deepslate_lapis_ore=160",
                "minecraft:diamond_ore=500",
                "minecraft:deepslate_diamond_ore=500",
                "minecraft:redstone_ore=60",
                "minecraft:deepslate_redstone_ore=100",
                "minecraft:emerald_ore=300",
                "minecraft:deepslate_emerald_ore=300",
                "minecraft:nether_gold_ore=200",
                "minecraft:nether_quartz_ore=1000",
                "minecraft:blackstone=200",
                "minecraft:gilded_blackstone=200",
                "minecraft:cobweb=50",
                "minecraft:reinforced_deepslate=5000",
                "minecraft:bedrock=2000",
                "tetra:forged_wall=100",
                "tetra:forged_fence=100",
                "tetra:forged_platform=100",
                "tetra:forged_platform_slab=100",
                "tetra:seeping_bedrock=2000"
            ]

            tagCosts = [
                "minecraft:deepslate_ores=200",
                "minecraft:ores=100",
                "minecraft:logs=15",
                "minecraft:mineable/pickaxe=10",
                "minecraft:mineable/axe=10",
                "minecraft:mineable/shovel=10"
            ]
            """;
        try {
            Files.writeString(CONFIG_PATH, defaultToml, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("写入默认配置失败: {}", e.getMessage());
        }
    }

    public static int getDurabilityCost(Block block) {
        return costCache.computeIfAbsent(block, BlockDurabilityConfig::computeDurabilityCost);
    }

    private static int computeDurabilityCost(Block block) {
        if (!blockCosts.isEmpty()) {
            ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(block);
            if (blockId != null) {
                Integer exact = blockCosts.get(blockId.toString());
                if (exact != null) return exact;
            }
        }

        if (!tagCosts.isEmpty()) {
            for (Map.Entry<TagKey<Block>, Integer> entry : tagCosts.entrySet()) {
                if (block.defaultBlockState().is(entry.getKey())) {
                    return entry.getValue();
                }
            }
        }

        return defaultCost;
    }

    public static boolean isToolBlacklisted(String toolId) {
        return toolBlacklist.contains(toolId);
    }

    public static boolean isToolBlacklisted(Item item) {
        return toolBlacklistItems.contains(item);
    }

    public static int getDefaultCost() {
        return defaultCost;
    }
}
package org.cmyk.config;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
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

/**
 * Tetra 工具挖掘要求配置管理器
 * 配置文件: config/cmyk/customs/tetra_tool_requirements.toml
 */
public class TetraToolConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Path CONFIG_PATH = FMLPaths.CONFIGDIR.get().resolve("cmyk/customs/tetra_tool_requirements.toml");
    /** 缓存哨兵：表示该方块没有精确/标签要求，需要回退到维度要求 */
    private static final Requirement NO_BLOCK_REQUIREMENT = new Requirement();

    private static Requirement defaultRequirements = new Requirement();
    private static final Map<ResourceLocation, Requirement> blockRequirements = new HashMap<>();
    private static final Map<TagKey<Block>, Requirement> parsedTagRequirements = new LinkedHashMap<>();
    private static final Map<ResourceLocation, Requirement> dimensionRequirements = new ConcurrentHashMap<>();
    private static final Map<Block, Requirement> blockRequirementCache = new ConcurrentHashMap<>();

    public static class Requirement {
        private float minEfficiency = 0.0f;
        private int minTier = 0;
        private List<String> requiredModules = new ArrayList<>();
        private String denyMessage = null;
        private boolean preventBareHand = false;

        public float getMinEfficiency() { return minEfficiency; }
        public int getMinTier() { return minTier; }
        public List<String> getRequiredModules() { return requiredModules; }
        public String getDenyMessage() { return denyMessage; }
        public boolean isPreventBareHand() { return preventBareHand; }

        public boolean hasEfficiencyCheck() { return minEfficiency > 0; }
        public boolean hasTierCheck() { return minTier > 0; }
        public boolean hasModuleCheck() { return requiredModules != null && !requiredModules.isEmpty(); }
        public boolean hasBareHandCheck() { return preventBareHand; }
    }

    public static void loadConfig() {
        reloadFromFile();
    }

    public static void reloadFromFile() {
        if (!Files.exists(CONFIG_PATH)) {
            try {
                Files.createDirectories(CONFIG_PATH.getParent());
                writeDefaultConfig();
            } catch (IOException e) {
                LOGGER.error("Failed to create default Tetra config: {}", e.getMessage());
                initMinimalDefaults();
                return;
            }
        }

        try (CommentedFileConfig cfg = CommentedFileConfig.of(CONFIG_PATH)) {
            cfg.load();
            parseConfig(cfg);
        } catch (Exception e) {
            LOGGER.error("Failed to load Tetra config: {}", e.getMessage());
            initMinimalDefaults();
        }
    }

    private static void parseConfig(Config config) {
        blockRequirements.clear();
        parsedTagRequirements.clear();
        dimensionRequirements.clear();
        blockRequirementCache.clear();
        defaultRequirements = new Requirement();

        if (config.contains("defaultRequirements")) {
            defaultRequirements = parseRequirement(config.get("defaultRequirements"));
        }

        if (config.contains("blockRequirements")) {
            Config blocks = config.get("blockRequirements");
            for (Config.Entry entry : blocks.entrySet()) {
                ResourceLocation rl = ResourceLocation.tryParse(entry.getKey());
                if (rl != null) {
                    blockRequirements.put(rl, parseRequirement(entry.getValue()));
                }
            }
        }

        if (config.contains("tagRequirements")) {
            Config tags = config.get("tagRequirements");
            for (Config.Entry entry : tags.entrySet()) {
                ResourceLocation rl = ResourceLocation.tryParse(entry.getKey());
                if (rl != null) {
                    parsedTagRequirements.put(BlockTags.create(rl), parseRequirement(entry.getValue()));
                }
            }
        }

        if (config.contains("dimensionRequirements")) {
            Config dims = config.get("dimensionRequirements");
            for (Config.Entry entry : dims.entrySet()) {
                ResourceLocation rl = ResourceLocation.tryParse(entry.getKey());
                if (rl != null) {
                    dimensionRequirements.put(rl, parseRequirement(entry.getValue()));
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Requirement parseRequirement(Object value) {
        Requirement req = new Requirement();
        if (value instanceof Config section) {
            req.minEfficiency = section.<Number>getOptional("minEfficiency").map(Number::floatValue).orElse(0f);
            req.minTier = section.<Number>getOptional("minTier").map(Number::intValue).orElse(0);
            if (section.contains("requiredModules")) {
                req.requiredModules = (List<String>) section.get("requiredModules");
            }
            if (section.contains("denyMessage")) {
                req.denyMessage = section.get("denyMessage");
            }
            if (section.contains("preventBareHand")) {
                req.preventBareHand = section.<Boolean>getOptional("preventBareHand").orElse(false);
            }
        }
        return req;
    }

    private static void writeDefaultConfig() {
        String defaultToml = """
            # Tetra 工具挖掘要求配置
            # 用于限制特定方块需要特定工具才能挖掘
            #
            # [defaultRequirements]                     全局默认要求（未匹配方块/标签/维度时使用）
            # [dimensionRequirements."modid:dim_id"]      按维度默认要求（当方块/标签未匹配时生效）
            # [blockRequirements."modid:block_id"]        精确方块匹配
            # [tagRequirements."modid:tag"]                 标签匹配
            #
            # 优先级: blockRequirements > tagRequirements > dimensionRequirements > defaultRequirements
            # 注意: 维度要求仅对具有硬度的方块生效，火焰、菌索等硬度为 0 的方块不受维度要求限制
            #
            # 每个要求可包含:
            #   minEfficiency   = 最低效率 (小数, 0=不检查)
            #   minTier         = 最低工具等级 (整数, 0=不检查)
            #   requiredModules = 需要的模块类型 (字符串列表, 如 ["pickaxe"])
            #   preventBareHand = 禁止空手挖掘 (true/false, 默认false)
            #   denyMessage     = 拒绝时的提示消息 (可选)

            [defaultRequirements]
            minEfficiency = 0.0
            minTier = 0
            denyMessage = "工具不符合挖掘要求"

            [dimensionRequirements."minecraft:the_nether"]
            minTier = 2
            denyMessage = "你需要更高的挖掘等级才能在此维度中挖掘方块"

            [blockRequirements."minecraft:stone"]
            minEfficiency = 1.0
            minTier = 1
            requiredModules = ["pickaxe"]
            denyMessage = "需要镐类工具"

            [blockRequirements."minecraft:iron_ore"]
            minEfficiency = 3.0
            minTier = 2
            requiredModules = ["pickaxe"]
            denyMessage = "需要更高效的镐类工具才能挖掘此方块"

            [blockRequirements."minecraft:diamond_ore"]
            minEfficiency = 5.0
            minTier = 3
            requiredModules = ["pickaxe"]
            denyMessage = "需要钻石级别或更高的镐类工具"

            [tagRequirements."minecraft:logs"]
            minEfficiency = 1.0
            requiredModules = ["axe"]
            preventBareHand = true
            denyMessage = "需要斧头工具"

            [tagRequirements."minecraft:mineable/pickaxe"]
            minEfficiency = 1.0
            requiredModules = ["pickaxe"]

            [tagRequirements."minecraft:mineable/axe"]
            minEfficiency = 1.0
            requiredModules = ["axe"]

            [tagRequirements."minecraft:mineable/shovel"]
            minEfficiency = 1.0
            requiredModules = ["shovel"]
            """;
        try {
            Files.writeString(CONFIG_PATH, defaultToml, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("Failed to write default Tetra config: {}", e.getMessage());
        }
    }

    private static void initMinimalDefaults() {
        defaultRequirements = new Requirement();
        blockRequirements.clear();
        parsedTagRequirements.clear();
        dimensionRequirements.clear();
        blockRequirementCache.clear();
    }

    public static Requirement getRequirement(Block block, ResourceLocation dimension) {
        return getRequirement(block, dimension, Float.POSITIVE_INFINITY);
    }

    /**
     * 获取方块挖掘要求。
     * 维度挖掘等级限制仅对具有硬度（hardness > 0）的方块生效，
     * 火焰、菌索等硬度为 0 的方块不受维度要求限制。
     */
    public static Requirement getRequirement(Block block, ResourceLocation dimension, float hardness) {
        Requirement blockReq = blockRequirementCache.computeIfAbsent(block, TetraToolConfig::computeBlockRequirement);
        if (blockReq != NO_BLOCK_REQUIREMENT) {
            return blockReq;
        }
        if (hardness <= 0.0f) {
            return defaultRequirements;
        }
        Requirement dimReq = getDimensionRequirement(dimension);
        return dimReq != null ? dimReq : defaultRequirements;
    }

    public static Requirement getDefaultRequirements() {
        return defaultRequirements;
    }

    private static Requirement computeBlockRequirement(Block block) {
        if (!blockRequirements.isEmpty()) {
            ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(block);
            if (blockId != null) {
                Requirement exact = blockRequirements.get(blockId);
                if (exact != null) return exact;
            }
        }

        if (!parsedTagRequirements.isEmpty()) {
            for (Map.Entry<TagKey<Block>, Requirement> entry : parsedTagRequirements.entrySet()) {
                if (block.defaultBlockState().is(entry.getKey())) {
                    return entry.getValue();
                }
            }
        }

        return NO_BLOCK_REQUIREMENT;
    }

    private static Requirement getDimensionRequirement(ResourceLocation dimension) {
        if (dimension != null) {
            return dimensionRequirements.get(dimension);
        }
        return null;
    }

    /**
     * 获取当前配置的全部维度挖掘要求快照，供 EMI 等展示集成动态读取。
     */
    public static Map<ResourceLocation, Requirement> getDimensionRequirements() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(dimensionRequirements));
    }

    public static boolean hasSpecificRequirement(Block block, ResourceLocation dimension) {
        Requirement blockReq = blockRequirementCache.computeIfAbsent(block, TetraToolConfig::computeBlockRequirement);
        if (blockReq != NO_BLOCK_REQUIREMENT) {
            return true;
        }
        return getDimensionRequirement(dimension) != null;
    }
}

package org.cmyk.config;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.Config;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

public class FoodConfig {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Path CONFIG_PATH = FMLPaths.CONFIGDIR.get().resolve("cmyk/customs/food_properties.toml");
    private static Map<String, FoodProperty> foodProperties = Collections.emptyMap();
    private static Map<Item, FoodProperty> itemProperties = Collections.emptyMap();

    public static void loadConfig() {
        reloadFromFile();
    }

    public static void reloadFromFile() {
        if (!Files.exists(CONFIG_PATH)) {
            ensureParentDirectory();
            writeDefaultConfig();
        }

        Map<String, FoodProperty> props = new HashMap<>();
        try (CommentedFileConfig cfg = CommentedFileConfig.of(CONFIG_PATH)) {
            cfg.load();
            for (Config.Entry entry : cfg.entrySet()) {
                String key = entry.getKey();
                Object value = entry.getValue();
                if (value instanceof Config section) {
                    int hunger = section.<Number>getOptional("hunger").map(Number::intValue).orElse(0);
                    float saturation = section.<Number>getOptional("saturation").map(Number::floatValue).orElse(0f);
                    Integer cooldown = section.<Number>getOptional("cooldown").map(Number::intValue).orElse(null);
                    Integer useDuration = section.<Number>getOptional("useDuration").map(Number::intValue).orElse(null);
                    props.put(key, new FoodProperty.Builder()
                            .hunger(hunger)
                            .saturation(saturation)
                            .cooldown(cooldown)
                            .useDuration(useDuration)
                            .build());
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load food config: {}", e.getMessage());
            applyDefaults();
            return;
        }
        foodProperties = props.isEmpty() ? Collections.emptyMap() : props;
        itemProperties = resolveItems(foodProperties);
    }

    private static Map<Item, FoodProperty> resolveItems(Map<String, FoodProperty> props) {
        if (props.isEmpty()) return Collections.emptyMap();
        Map<Item, FoodProperty> resolved = new HashMap<>(props.size());
        for (Map.Entry<String, FoodProperty> entry : props.entrySet()) {
            ResourceLocation rl = ResourceLocation.tryParse(entry.getKey());
            if (rl == null) continue;
            Item item = ForgeRegistries.ITEMS.getValue(rl);
            if (item != null) {
                resolved.put(item, entry.getValue());
            }
        }
        return resolved;
    }

    public static FoodProperty getFoodProperty(String foodId) {
        return foodProperties.get(foodId);
    }

    public static FoodProperty getFoodProperty(Item item) {
        return itemProperties.get(item);
    }

    public static class FoodProperty {
        private final int hunger;
        private final float saturation;
        private final Integer cooldown;
        private final Integer useDuration;

        private FoodProperty(Builder builder) {
            this.hunger = builder.hunger;
            this.saturation = builder.saturation;
            this.cooldown = builder.cooldown;
            this.useDuration = builder.useDuration;
        }

        public int getHunger() { return hunger; }
        public float getSaturation() { return saturation; }
        public Integer getCooldown() { return cooldown; }
        public Integer getUseDuration() { return useDuration; }

        public static class Builder {
            private int hunger;
            private float saturation;
            private Integer cooldown;
            private Integer useDuration;

            public Builder hunger(int hunger) { this.hunger = hunger; return this; }
            public Builder saturation(float saturation) { this.saturation = saturation; return this; }
            public Builder cooldown(Integer cooldown) { this.cooldown = cooldown; return this; }
            public Builder useDuration(Integer useDuration) { this.useDuration = useDuration; return this; }

            public FoodProperty build() { return new FoodProperty(this); }
        }
    }

    private static void ensureParentDirectory() {
        Path parent = CONFIG_PATH.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                LOGGER.error("Failed to create food config directory: {}", e.getMessage());
            }
        }
    }

    private static void writeDefaultConfig() {
        String defaultToml = """
            # 食物属性配置
            # 格式: [modid:food_id]
            #   hunger     = 饱食度恢复值 (整数)
            #   saturation = 饱和度恢复值 (小数)
            #   cooldown   = 冷却时间/tick, 可选, 不设置则自动计算
            #   useDuration = 食用时间/tick, 可选

            ["minecraft:wheat_seeds"]
            hunger = 0
            saturation = 1.0
            useDuration = 50
            """;
        try {
            Files.writeString(CONFIG_PATH, defaultToml, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("Failed to write default food config: {}", e.getMessage());
        }

        applyDefaults();
    }

    private static void applyDefaults() {
        Map<String, FoodProperty> runtimeDefaults = new HashMap<>();
        runtimeDefaults.put("minecraft:wheat_seeds", new FoodProperty.Builder()
                .hunger(0).saturation(1.0f).useDuration(50).build());
        foodProperties = runtimeDefaults;
        itemProperties = resolveItems(runtimeDefaults);
    }
}
package org.cmyk.config;

import net.minecraftforge.common.ForgeConfigSpec;

public class CommonConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLE_DURABILITY;
    public static final ForgeConfigSpec.BooleanValue ENABLE_TETRA_TOOL_CHECK;
    public static final ForgeConfigSpec.BooleanValue ENABLE_FOOD_OVERRIDE;
    public static final ForgeConfigSpec.BooleanValue ENABLE_SEED_EATING;
    public static final ForgeConfigSpec.BooleanValue ENABLE_FOOD_COOLDOWN;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("modules").comment(
            "模块开关",
            "设为 false 可禁用对应功能，无需重启客户端（/reload 或重进世界生效）"
        );

        ENABLE_DURABILITY = builder
                .comment("工具耐久消耗系统：挖掘方块时工具消耗额外耐久，剩余耐久不足时按剩余耐久扣除并在耗尽后损坏")
                .define("enableDurability", true);

        ENABLE_TETRA_TOOL_CHECK = builder
                .comment("Tetra 工具挖掘限制：要求特定方块必须用 Tetra 模块化工具挖掘")
                .define("enableTetraToolCheck", true);

        ENABLE_FOOD_OVERRIDE = builder
                .comment("食物属性覆写：按 food_properties.toml 覆写食物饱食度/饱和度")
                .define("enableFoodOverride", true);

        ENABLE_SEED_EATING = builder
                .comment("小麦种子进食：允许右键食用小麦种子")
                .define("enableSeedEating", true);

        ENABLE_FOOD_COOLDOWN = builder
                .comment("食物冷却：食用后添加冷却时间（需要 enableFoodOverride=true）")
                .define("enableFoodCooldown", true);

        builder.pop();

        SPEC = builder.build();
    }
}

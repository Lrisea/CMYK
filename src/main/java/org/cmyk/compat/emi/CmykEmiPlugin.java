package org.cmyk.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.cmyk.config.TetraToolConfig;

import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * EMI 可选集成：根据当前加载的维度自动生成虚拟物品，
 * 并在虚拟物品上添加动态读取配置的维度挖掘等级 info 页面。
 * 未安装 EMI 时此类不会被加载。
 */
@EmiEntrypoint
public class CmykEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        Map<ResourceLocation, TetraToolConfig.Requirement> dimensionRequirements = TetraToolConfig.getDimensionRequirements();
        int defaultMinTier = TetraToolConfig.getDefaultRequirements().getMinTier();

        for (ResourceLocation dimension : getLoadedDimensions()) {
            TetraToolConfig.Requirement requirement = dimensionRequirements.get(dimension);
            int minTier = requirement != null ? requirement.getMinTier() : defaultMinTier;

            Component dimensionName = getDimensionName(dimension);
            Component description = minTier > 0
                    ? Component.translatable("emi.cmyk.dimension_min_tier.description", dimensionName, minTier)
                    : Component.translatable("emi.cmyk.dimension_min_tier.no_requirement", dimensionName);
            Component itemName = Component.translatable("emi.cmyk.dimension_stack.name", dimensionName);

            DimensionEmiStack stack = new DimensionEmiStack(dimension, itemName, description);
            registry.addEmiStack(stack);
            registry.addAlias(stack, Component.literal(dimension.toString()));
            registry.addRecipe(new EmiInfoRecipe(
                    java.util.List.of(stack),
                    java.util.List.of(description),
                    new ResourceLocation("cmyk", "emi_info/dimension_min_tier/" + dimension.getNamespace() + "/" + dimension.getPath())
            ));
        }
    }

    private static Set<ResourceLocation> getLoadedDimensions() {
        Set<ResourceLocation> dimensions = new TreeSet<>(Comparator.comparing(ResourceLocation::toString));
        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener connection = minecraft.getConnection();
        if (connection != null) {
            for (ResourceKey<Level> key : connection.levels()) {
                dimensions.add(key.location());
            }
        }
        if (dimensions.isEmpty() && minecraft.level != null) {
            dimensions.add(minecraft.level.dimension().location());
        }
        return dimensions;
    }

    private static Component getDimensionName(ResourceLocation dimension) {
        String translationKey = "dimension." + dimension.getNamespace() + "." + dimension.getPath();
        return Component.translatableWithFallback(translationKey, dimension.toString());
    }
}

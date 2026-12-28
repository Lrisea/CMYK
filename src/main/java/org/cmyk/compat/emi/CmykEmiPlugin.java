package org.cmyk.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.Items;
import org.cmyk.config.TetraToolConfig;

import java.util.List;
import java.util.Map;

/**
 * EMI 可选集成：为配置了最低挖掘等级的维度注册动态 info 页面。
 * 未安装 EMI 时此类不会被加载。
 */
@EmiEntrypoint
public class CmykEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        for (Map.Entry<ResourceLocation, TetraToolConfig.Requirement> entry : TetraToolConfig.getDimensionRequirements().entrySet()) {
            ResourceLocation dimension = entry.getKey();
            TetraToolConfig.Requirement requirement = entry.getValue();
            if (requirement == null || !requirement.hasTierCheck()) {
                continue;
            }

            Component dimensionName = getDimensionName(dimension);
            Component description = Component.translatable(
                    "emi.cmyk.dimension_min_tier.description",
                    dimensionName,
                    requirement.getMinTier()
            );
            ResourceLocation id = new ResourceLocation(
                    "cmyk",
                    "emi_info/dimension_min_tier/" + dimension.getNamespace() + "/" + dimension.getPath()
            );
            registry.addRecipe(new EmiInfoRecipe(
                    List.of(EmiStack.of(getDimensionIcon(dimension))),
                    List.of(description),
                    id
            ));
        }
    }

    private static Component getDimensionName(ResourceLocation dimension) {
        String translationKey = "dimension." + dimension.getNamespace() + "." + dimension.getPath();
        return Component.translatableWithFallback(translationKey, dimension.toString());
    }

    private static ItemLike getDimensionIcon(ResourceLocation dimension) {
        if ("minecraft".equals(dimension.getNamespace())) {
            return switch (dimension.getPath()) {
                case "overworld" -> Items.GRASS_BLOCK;
                case "the_nether" -> Items.NETHERRACK;
                case "the_end" -> Items.END_STONE;
                default -> Items.COMPASS;
            };
        }
        return Items.COMPASS;
    }
}

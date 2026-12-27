package org.cmyk.recipe;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.crafting.CraftingHelper;
import org.cmyk.durability_overhaul.CMYKDurabilityOverhaul;

/**
 * 自定义配方原料类型注册。
 * <p>
 * Forge 1.20.1 的原料类型通过 {@link CraftingHelper#register(ResourceLocation, net.minecraftforge.common.crafting.IIngredientSerializer)}
 * 直接注册，需要在配方加载前完成。
 */
public class ModIngredients {

    public static final ResourceLocation TETRA_DOUBLE_HAMMER_ID =
            new ResourceLocation(CMYKDurabilityOverhaul.MODID, "tetra_double_hammer");

    public static final TetraDoubleHammerIngredient.Serializer TETRA_DOUBLE_HAMMER =
            new TetraDoubleHammerIngredient.Serializer();

    public static void register() {
        CraftingHelper.register(TETRA_DOUBLE_HAMMER_ID, TETRA_DOUBLE_HAMMER);
    }

    private ModIngredients() {
    }
}

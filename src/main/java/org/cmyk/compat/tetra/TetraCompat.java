package org.cmyk.compat.tetra;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.fml.ModList;
import se.mickelus.tetra.items.modular.ModularItem;
import se.mickelus.tetra.module.data.ToolData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class TetraCompat {
    private static Boolean tetraLoaded;

    public static boolean isTetraLoaded() {
        if (tetraLoaded == null) {
            tetraLoaded = ModList.get().isLoaded("tetra");
        }
        return tetraLoaded;
    }

    public static boolean isTetraTool(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof ModularItem;
    }

    public static float getEffectiveEfficiency(ItemStack stack, BlockState state) {
        if (!(stack.getItem() instanceof ModularItem modularItem)) {
            return 0.0f;
        }

        ToolData toolData = modularItem.getToolData(stack);
        if (toolData == null) return stack.getDestroySpeed(state);

        float maxEff = 0f;
        for (Float val : toolData.efficiencyMap.values()) {
            if (val > maxEff) maxEff = val;
        }
        return maxEff > 0 ? maxEff : stack.getDestroySpeed(state);
    }

    public static int getHarvestTier(ItemStack stack) {
        if (!(stack.getItem() instanceof ModularItem modularItem)) {
            return 0;
        }

        ToolData toolData = modularItem.getToolData(stack);
        if (toolData == null) return 0;

        int maxTier = 0;
        for (Float val : toolData.levelMap.values()) {
            maxTier = Math.max(maxTier, val.intValue());
        }
        return maxTier;
    }

    public static List<String> getInstalledModules(ItemStack stack) {
        if (!(stack.getItem() instanceof ModularItem modularItem)) {
            return Collections.emptyList();
        }

        ToolData toolData = modularItem.getToolData(stack);
        if (toolData == null) return Collections.emptyList();

        Map<ToolAction, Float> levelMap = toolData.levelMap;
        if (levelMap.isEmpty()) return Collections.emptyList();

        List<String> modules = new ArrayList<>(levelMap.size());
        for (Map.Entry<ToolAction, Float> entry : levelMap.entrySet()) {
            if (entry.getValue() <= 0) continue;
            String name = entry.getKey().name();
            if (!name.endsWith("_dig")) continue;
            String module = name.substring(0, name.length() - 4);
            if (!modules.contains(module)) {
                modules.add(module);
            }
        }
        return modules;
    }
}

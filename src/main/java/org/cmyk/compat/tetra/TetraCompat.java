package org.cmyk.compat.tetra;

import com.mojang.logging.LogUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

public class TetraCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean checked;
    private static boolean tetraLoaded;
    private static boolean reflectionReady;
    private static Class<?> modularItemClass;
    private static Method getToolDataMethod;
    private static Method toolDataGetLevelMethod;
    private static Method toolDataGetEfficiencyMethod;
    private static Field levelMapField;
    private static Field efficiencyMapField;

    private static final Set<String> KNOWN_TOOL_ACTIONS = new LinkedHashSet<>();

    public static boolean isTetraLoaded() {
        if (!checked) {
            checked = true;
            tetraLoaded = ModList.get().isLoaded("tetra");
            if (tetraLoaded) {
                initReflection();
            }
        }
        return tetraLoaded;
    }

    private static void initReflection() {
        try {
            modularItemClass = Class.forName("se.mickelus.tetra.items.modular.ModularItem");
            getToolDataMethod = modularItemClass.getMethod("getToolData", ItemStack.class);
            Class<?> tdClass = Class.forName("se.mickelus.tetra.module.data.ToolData");

            try {
                toolDataGetLevelMethod = tdClass.getMethod("getLevel", ToolAction.class);
            } catch (NoSuchMethodException e) {
                toolDataGetLevelMethod = null;
            }
            try {
                toolDataGetEfficiencyMethod = tdClass.getMethod("getEfficiency", ToolAction.class);
            } catch (NoSuchMethodException e) {
                toolDataGetEfficiencyMethod = null;
            }

            levelMapField = findFieldUpwards(tdClass, "levelMap");
            efficiencyMapField = findFieldUpwards(tdClass, "efficiencyMap");

            if (getToolDataMethod != null && levelMapField != null) {
                reflectionReady = true;
                buildKnownToolActions();
            } else {
                LOGGER.error("TetraCompat: core reflection targets missing");
                reflectionReady = false;
            }
        } catch (Exception e) {
            LOGGER.error("TetraCompat: reflection init failed: {}", e.getMessage());
            reflectionReady = false;
        }
    }

    public static void resetReflection() {
        checked = false;
        tetraLoaded = false;
        reflectionReady = false;
        modularItemClass = null;
        getToolDataMethod = null;
        toolDataGetLevelMethod = null;
        toolDataGetEfficiencyMethod = null;
        levelMapField = null;
        efficiencyMapField = null;
    }

    public static Set<String> getKnownToolActions() {
        return Collections.unmodifiableSet(KNOWN_TOOL_ACTIONS);
    }

    private static void buildKnownToolActions() {
        KNOWN_TOOL_ACTIONS.add("pickaxe");
        KNOWN_TOOL_ACTIONS.add("axe");
        KNOWN_TOOL_ACTIONS.add("shovel");
        KNOWN_TOOL_ACTIONS.add("hoe");
        KNOWN_TOOL_ACTIONS.add("hammer");
        KNOWN_TOOL_ACTIONS.add("cut");
        KNOWN_TOOL_ACTIONS.add("pry");
    }

    public static boolean isTetraTool(ItemStack stack) {
        if (stack.isEmpty() || !reflectionReady || modularItemClass == null) return false;
        return modularItemClass.isInstance(stack.getItem());
    }

    public static float getEffectiveEfficiency(ItemStack stack, BlockState state) {
        if (!reflectionReady || modularItemClass == null
                || !modularItemClass.isInstance(stack.getItem()))
            return 0.0f;

        Object toolData = getToolData(stack);
        if (toolData == null) return stack.getDestroySpeed(state);

        float maxEff = 0f;
        for (Float val : getEfficiencyMap(toolData).values()) {
            if (val > maxEff) maxEff = val;
        }
        return maxEff > 0 ? maxEff : stack.getDestroySpeed(state);
    }

    public static int getHarvestTier(ItemStack stack) {
        if (!reflectionReady || modularItemClass == null
                || !modularItemClass.isInstance(stack.getItem()))
            return 0;

        Object toolData = getToolData(stack);
        if (toolData == null) return 0;

        int maxTier = 0;
        for (Float val : getLevelMap(toolData).values()) {
            maxTier = Math.max(maxTier, val.intValue());
        }
        return maxTier;
    }

    public static List<String> getInstalledModules(ItemStack stack) {
        if (!reflectionReady || modularItemClass == null
                || !modularItemClass.isInstance(stack.getItem()))
            return Collections.emptyList();

        Object toolData = getToolData(stack);
        if (toolData == null) return Collections.emptyList();

        Map<ToolAction, Float> levelMap = getLevelMap(toolData);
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

    private static Object getToolData(ItemStack stack) {
        try {
            return getToolDataMethod.invoke(stack.getItem(), stack);
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<ToolAction, Float> getLevelMap(Object toolData) {
        if (levelMapField != null) {
            try {
                Map<ToolAction, Float> map = (Map<ToolAction, Float>) levelMapField.get(toolData);
                return map != null ? map : Collections.emptyMap();
            } catch (Exception ignored) {}
        }
        return Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    private static Map<ToolAction, Float> getEfficiencyMap(Object toolData) {
        if (efficiencyMapField != null) {
            try {
                Map<ToolAction, Float> map = (Map<ToolAction, Float>) efficiencyMapField.get(toolData);
                return map != null ? map : Collections.emptyMap();
            } catch (Exception ignored) {}
        }
        return Collections.emptyMap();
    }

    private static Field findFieldUpwards(Class<?> clazz, String name) {
        while (clazz != null) {
            try {
                Field f = clazz.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        }
        return null;
    }
}
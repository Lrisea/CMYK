package org.cmyk.event;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.cmyk.compat.tetra.TetraCompat;
import org.cmyk.config.TetraToolConfig;

import java.util.List;

/**
 * Tetra 工具挖掘要求检查处理器
 */
public class TetraToolCheckHandler {

    /**
     * 检查玩家手持工具是否符合目标方块的 Tetra 挖掘要求
     *
     * @param player 玩家
     * @param stack  手持物品
     * @param block  目标方块
     * @param state  目标方块状态
     * @return 拒绝消息，若通过检查返回 null
     */
    public static Component check(Player player, ItemStack stack, Block block, BlockState state, TetraToolConfig.Requirement req) {
        if (!TetraCompat.isTetraLoaded()) {
            return null;
        }

        boolean isTetra = TetraCompat.isTetraTool(stack);

        // 检查是否禁止空手挖掘
        if (req.hasBareHandCheck() && !isTetra) {
            return buildDenyMessage(req, Component.translatable("cmyk.tool_check.bare_hand"));
        }

        // 检查效率要求
        if (req.hasEfficiencyCheck()) {
            float efficiency = isTetra
                ? TetraCompat.getEffectiveEfficiency(stack, state)
                : getVanillaEfficiency(stack, state);
            if (efficiency < req.getMinEfficiency()) {
                return buildDenyMessage(req, Component.translatable("cmyk.tool_check.efficiency_fail", req.getMinEfficiency(), String.format("%.2f", efficiency)));
            }
        }

        // 检查等级要求
        if (req.hasTierCheck()) {
            int tier = isTetra
                ? TetraCompat.getHarvestTier(stack)
                : getVanillaHarvestTier(stack);
            if (tier < req.getMinTier()) {
                return buildDenyMessage(req, Component.translatable("cmyk.tool_check.tier_fail", req.getMinTier(), tier));
            }
        }

        // 检查模块类型要求
        if (req.hasModuleCheck() && isTetra) {
            List<String> installedModules = TetraCompat.getInstalledModules(stack);
            List<String> requiredModules = req.getRequiredModules();
            boolean hasRequired = false;
            for (String required : requiredModules) {
                for (String installed : installedModules) {
                    if (installed.equalsIgnoreCase(required)) {
                        hasRequired = true;
                        break;
                    }
                }
                if (hasRequired) break;
            }
            if (!hasRequired) {
                return buildDenyMessage(req, Component.translatable("cmyk.tool_check.module_missing", String.join(", ", requiredModules)));
            }
        }

        return null;
    }

    /**
     * 获取原版工具效率作为回退
     */
    private static float getVanillaEfficiency(ItemStack stack, BlockState state) {
        return stack.getDestroySpeed(state);
    }

    /**
     * 获取原版工具挖掘等级作为回退
     */
    private static int getVanillaHarvestTier(ItemStack stack) {
        // 原版工具没有明确等级 API，返回 0 表示无法精确判断
        return 0;
    }

    private static Component buildDenyMessage(TetraToolConfig.Requirement req, Component detail) {
        String configMsg = req.getDenyMessage();
        Component base = (configMsg != null && !configMsg.isEmpty())
                ? Component.literal(configMsg)
                : Component.translatable("cmyk.tool_check.default_deny");
        return Component.translatable("cmyk.tool_check.separator", base, detail);
    }
}

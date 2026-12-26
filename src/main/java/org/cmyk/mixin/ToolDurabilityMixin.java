package org.cmyk.mixin;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import org.cmyk.config.BlockDurabilityConfig;
import org.cmyk.util.BlockTracker;
import org.cmyk.durability_overhaul.CMYKDurabilityOverhaul;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class ToolDurabilityMixin {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean hurtInProgress = false;

    @Inject(
        method = "hurt",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void onHurt(int amount, RandomSource random, ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (hurtInProgress) return;

        try {
            ItemStack stack = (ItemStack)(Object)this;

            if (stack.isEmpty() || !stack.isDamageableItem()) {
                return;
            }

            if (CMYKDurabilityOverhaul.isToolBlacklisted(stack)) {
                return;
            }

            int currentDamage = stack.getDamageValue();
            int maxDamage = stack.getMaxDamage();

            if (currentDamage >= maxDamage - 1) {
                return;
            }

            int unbreakingLevel = stack.getEnchantmentLevel(Enchantments.UNBREAKING);

            if (player != null) {
                hurtInProgress = true;

                Block targetedBlock = BlockTracker.getTargetBlock(player);

                int originalTotalDamage = BlockDurabilityConfig.getDefaultCost();
                if (targetedBlock != null) {
                    originalTotalDamage = BlockDurabilityConfig.getDurabilityCost(targetedBlock);
                }

                // 耐久附魔统一在此处结算：每级减少 10% 耐久消耗（最高减免 90%），四舍五入且最低为 1
                float reduction = Math.min(0.9F, unbreakingLevel * 0.1F);
                int reducedDamage = Math.max(1, Math.round(originalTotalDamage * (1.0F - reduction)));
                int remainingDurability = maxDamage - currentDamage;
                int actualDamage = Math.min(reducedDamage, remainingDurability);

                stack.setDamageValue(currentDamage + actualDamage);

                cir.setReturnValue(false);
                cir.cancel();

                BlockTracker.clearTargetBlock(player);
            }
        } catch (Exception e) {
            LOGGER.error("ToolDurabilityMixin error: {}", e.getMessage(), e);
        } finally {
            hurtInProgress = false;
        }
    }
}

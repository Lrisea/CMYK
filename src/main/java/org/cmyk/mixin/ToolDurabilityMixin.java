package org.cmyk.mixin;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import org.cmyk.compat.tetra.TetraCompat;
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

    @Inject(
        method = "hurt(ILnet/minecraft/util/RandomSource;Lnet/minecraft/server/level/ServerPlayer;)Z",
        at = @At("HEAD"),
        cancellable = true,
        require = 1
    )
    private void onHurt(int amount, RandomSource random, ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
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

            if (player == null) {
                return;
            }

            int unbreakingLevel = stack.getEnchantmentLevel(Enchantments.UNBREAKING);

            Block targetedBlock = BlockTracker.getTargetBlock(player);

            int originalTotalDamage = BlockDurabilityConfig.getDefaultCost();
            if (targetedBlock != null) {
                originalTotalDamage = BlockDurabilityConfig.getDurabilityCost(targetedBlock);
            }

            // 耐久附魔统一在此处结算：每级减少 10% 耐久消耗（最高减免 90%），四舍五入且最低为 1
            float reduction = Math.min(0.9F, unbreakingLevel * 0.1F);
            int reducedDamage = Math.max(1, Math.round(originalTotalDamage * (1.0F - reduction)));
            // 正常结算本次消耗并按上限截断，避免出现负耐久：
            // 普通工具到达 maxDamage 后返回 true，由原版 hurtAndBreak 执行损坏移除/回调；
            // Tetra 工具到达自身损坏阈值（maxDamage - 1）后保留物品，可放回加工台修复
            boolean tetraTool = TetraCompat.isTetraTool(stack);
            int damageCap = tetraTool ? Math.max(0, maxDamage - 1) : maxDamage;
            int newDamage = Math.min(damageCap, currentDamage + reducedDamage);

            stack.setDamageValue(newDamage);

            boolean broken = !tetraTool && newDamage >= maxDamage;
            cir.setReturnValue(broken);
            cir.cancel();

            BlockTracker.clearTargetBlock(player);
        } catch (Exception e) {
            LOGGER.error("ToolDurabilityMixin error: {}", e.getMessage(), e);
        }
    }
}

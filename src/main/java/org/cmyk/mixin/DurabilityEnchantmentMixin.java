package org.cmyk.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.DigDurabilityEnchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DigDurabilityEnchantment.class)
public abstract class DurabilityEnchantmentMixin {

    @Inject(method = "shouldIgnoreDurabilityDrop", at = @At("HEAD"), cancellable = true)
    private static void onShouldIgnoreDurabilityDrop(ItemStack stack, int level, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
        float chance = level * 0.1F;
        cir.setReturnValue(random.nextFloat() < chance);
    }
}
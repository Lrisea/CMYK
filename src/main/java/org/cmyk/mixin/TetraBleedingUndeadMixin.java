package org.cmyk.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import se.mickelus.tetra.effect.ItemEffectHandler;

/**
 * Tetra 在 ItemEffectHandler#applyHitEffects 中硬编码了亡灵免疫：
 * `MobType.UNDEAD.equals(target.getMobType())` 成立时直接跳过流血（bleeding）判定。
 * 这里把该处取到的生物类型伪造成非亡灵，使亡灵沿用 Tetra 原本的概率/等级/时长逻辑。
 */
@Mixin(ItemEffectHandler.class)
public class TetraBleedingUndeadMixin {

    @Redirect(
            method = "applyHitEffects",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;getMobType()Lnet/minecraft/world/entity/MobType;"
            ),
            require = 1
    )
    private static MobType cmyk$allowBleedingOnUndead(LivingEntity target) {
        MobType mobType = target.getMobType();
        return mobType == MobType.UNDEAD ? MobType.UNDEFINED : mobType;
    }
}

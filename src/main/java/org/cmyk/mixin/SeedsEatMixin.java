package org.cmyk.mixin;

import org.cmyk.config.FoodConfig;
import org.cmyk.config.CommonConfig;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
public abstract class SeedsEatMixin {

    // 非潜行右键开始“进食”流程；潜行保持原版行为（允许种植）
    @Inject(method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResultHolder;", at = @At("HEAD"), cancellable = true)
    private void cmyk$startEatWhenSneak(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.WHEAT_SEEDS)) return;
        if (!CommonConfig.ENABLE_SEED_EATING.get()) return;
        if (player.isSecondaryUseActive()) return;
        player.startUsingItem(hand);
        cir.setReturnValue(InteractionResultHolder.consume(player.getItemInHand(hand)));
    }

    // 使用动画改为进食
    @Inject(method = "getUseAnimation(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/UseAnim;", at = @At("HEAD"), cancellable = true)
    private void cmyk$useAnim(ItemStack stack, CallbackInfoReturnable<UseAnim> cir) {
        if (!stack.is(Items.WHEAT_SEEDS)) return;
        if (!CommonConfig.ENABLE_SEED_EATING.get()) return;
        cir.setReturnValue(UseAnim.EAT);
    }

    // 进食用时：优先读取配置，未配置时默认 50 tick
    @Inject(method = "getUseDuration(Lnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true)
    private void cmyk$useDuration(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (!stack.is(Items.WHEAT_SEEDS)) return;
        if (!CommonConfig.ENABLE_SEED_EATING.get()) return;
        FoodConfig.FoodProperty cfg = FoodConfig.getFoodProperty(stack.getItem());
        Integer configured = cfg != null ? cfg.getUseDuration() : null;
        cir.setReturnValue(configured != null && configured > 0 ? configured : 50);
    }

    // 对方块右键：非潜行改为进入进食，潜行保持原版（允许种植）
    @Inject(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;", at = @At("HEAD"), cancellable = true)
    private void cmyk$useOn(UseOnContext ctx, CallbackInfoReturnable<InteractionResult> cir) {
        if (!ctx.getItemInHand().is(Items.WHEAT_SEEDS)) return;
        if (!CommonConfig.ENABLE_SEED_EATING.get()) return;
        Player player = ctx.getPlayer();
        if (player == null || player.isSecondaryUseActive()) return;

        // Return PASS so the game will call Item.use afterwards, where we start using/eating
        cir.setReturnValue(InteractionResult.PASS);
    }

    // 完成进食时应用配置的饱食/饱和，并消耗物品
    @Inject(method = "finishUsingItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void cmyk$finish(ItemStack stack, Level level, LivingEntity entity, CallbackInfoReturnable<ItemStack> cir) {
        if (!stack.is(Items.WHEAT_SEEDS)) return;
        if (!CommonConfig.ENABLE_SEED_EATING.get()) return;
        if (level.isClientSide || !(entity instanceof Player player)) return;

        FoodConfig.FoodProperty cfg = FoodConfig.getFoodProperty(stack.getItem());
        if (cfg == null) return;

        FoodData stats = player.getFoodData();
        int newFood = stats.getFoodLevel() + Math.max(0, cfg.getHunger());
        newFood = Math.min(20, Math.max(0, newFood));
        float newSat = stats.getSaturationLevel() + Math.max(0f, cfg.getSaturation());
        newSat = Math.min(newFood, Math.max(0f, newSat));
        stats.setFoodLevel(newFood);
        stats.setSaturation(newSat);

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 1.0F, 1.0F);

        cir.setReturnValue(stack);
        cir.cancel();
    }
}

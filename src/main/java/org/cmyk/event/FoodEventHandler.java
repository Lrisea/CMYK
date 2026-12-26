package org.cmyk.event;

import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.cmyk.config.CommonConfig;
import org.cmyk.config.FoodConfig;

public class FoodEventHandler {

    @SubscribeEvent
    public void onFoodEaten(LivingEntityUseItemEvent.Finish event) {
        if (!CommonConfig.ENABLE_FOOD_OVERRIDE.get()) return;

        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        ItemStack foodStack = event.getItem();
        Item foodItem = foodStack.getItem();

        FoodProperties props = foodStack.getFoodProperties(player);
        FoodConfig.FoodProperty foodProperty = FoodConfig.getFoodProperty(foodItem);
        if (foodProperty != null && props != null) {
            FoodData stats = player.getFoodData();
            stats.setFoodLevel(stats.getFoodLevel() - props.getNutrition() + foodProperty.getHunger());
            stats.setSaturation(stats.getSaturationLevel() - props.getSaturationModifier() + foodProperty.getSaturation());
        }

        if (CommonConfig.ENABLE_FOOD_COOLDOWN.get()) {
            Integer manualCooldown = (foodProperty != null) ? foodProperty.getCooldown() : null;
            int cooldownTicks;
            if (manualCooldown != null && manualCooldown > 0) {
                cooldownTicks = manualCooldown;
            } else {
                if (props != null) {
                    int nutrition = props.getNutrition();
                    float saturationGain = nutrition * props.getSaturationModifier() * 2.0F;
                    cooldownTicks = Math.max(0, Math.round((nutrition + saturationGain) * 20f));
                } else if (foodProperty != null) {
                    int nutrition = Math.max(0, foodProperty.getHunger());
                    float saturationGain = Math.max(0f, foodProperty.getSaturation());
                    cooldownTicks = Math.max(0, Math.round((nutrition + saturationGain) * 20f));
                } else {
                    cooldownTicks = 0;
                }
            }

            if (cooldownTicks > 0) {
                player.getCooldowns().addCooldown(foodItem, cooldownTicks);
            }
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.WHEAT_SEEDS)) return;
        if (!CommonConfig.ENABLE_SEED_EATING.get()) return;

        Player player = event.getEntity();
        // 潜行右键保持原版行为，允许正常种植
        if (player.isSecondaryUseActive()) return;
        Item item = stack.getItem();

        if (player.getCooldowns().isOnCooldown(item)) {
            return;
        }
        event.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.DENY);
        event.setUseItem(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
        player.startUsingItem(event.getHand());
    }
}
package org.cmyk.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import org.cmyk.compat.tetra.TetraCompat;
import org.cmyk.config.BlockDurabilityConfig;
import org.cmyk.config.FoodConfig;
import org.cmyk.config.TetraToolConfig;
import org.cmyk.durability_overhaul.CMYKDurabilityOverhaul;
import org.cmyk.event.TetraToolCheckHandler;
import org.cmyk.recipe.TetraDoubleHammerIngredient;
import org.cmyk.util.BlockTracker;
import se.mickelus.tetra.effect.ItemEffect;
import se.mickelus.tetra.effect.ItemEffectHandler;
import se.mickelus.tetra.effect.potion.BleedingPotionEffect;
import se.mickelus.tetra.items.modular.IModularItem;
import se.mickelus.tetra.module.ItemModuleMajor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 无头服务端自动化测试，可通过 {@code ./gradlew runGameTestServer} 执行。
 * 测试会临时写入独立配置并在结束后恢复原配置，保证结果不受本地配置影响。
 */
@GameTestHolder("cmyk")
@PrefixGameTestTemplate(false)
public class DurabilityOverhaulGameTests {

    private static final String TEMPLATE = "verify_empty";
    private static final String TEMPLATE_NS = "cmyk";

    private static final Path CONFIG_DIR = FMLPaths.CONFIGDIR.get().resolve("cmyk/customs");
    private static final Path DURABILITY_CFG = CONFIG_DIR.resolve("durability_costs.toml");
    private static final Path TETRA_CFG = CONFIG_DIR.resolve("tetra_tool_requirements.toml");
    private static final Path FOOD_CFG = CONFIG_DIR.resolve("food_properties.toml");

    private static final String DURABILITY_TOML = """
            defaultCost = 10

            toolBlacklist = [
                "minecraft:carrot_on_a_stick"
            ]

            blockCosts = [
                "minecraft:iron_ore=50"
            ]

            tagCosts = [
                "minecraft:logs=15"
            ]
            """;

    private static final String TETRA_TOML = """
            [defaultRequirements]
            minEfficiency = 0.0
            minTier = 0
            denyMessage = "deny"

            [dimensionRequirements."minecraft:the_nether"]
            minTier = 2

            [tagRequirements."forge:stone"]
            minEfficiency = 3.0
            requiredModules = ["pickaxe"]

            [tagRequirements."minecraft:logs"]
            minEfficiency = 3.0
            requiredModules = ["axe"]
            preventBareHand = true
            """;

    private static final String FOOD_TOML = """
            ["minecraft:wheat_seeds"]
            hunger = 2
            saturation = 1.5
            useDuration = 40

            ["minecraft:bread"]
            hunger = 2
            saturation = 3.0
            cooldown = 100
            """;

    private static final String FOOD_CLAMP_TOML = """
            ["minecraft:bread"]
            hunger = 50
            saturation = 100.0
            cooldown = 100
            """;

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void checkEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + ": expected=" + expected + ", actual=" + actual);
        }
    }

    private static void checkClose(float expected, float actual, String message) {
        if (Math.abs(expected - actual) > 0.01f) {
            throw new AssertionError(message + ": expected=" + expected + ", actual=" + actual);
        }
    }

    private static FakePlayer newFakePlayer(ServerLevel level) {
        return FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "cmyk_gametest"));
    }

    private static void withConfigs(Map<Path, String> files, Runnable reload, ThrowingRunnable test) {
        Map<Path, byte[]> originals = new java.util.HashMap<>();
        for (Path path : files.keySet()) {
            try {
                if (Files.exists(path)) {
                    originals.put(path, Files.readAllBytes(path));
                }
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        try {
            for (Map.Entry<Path, String> entry : files.entrySet()) {
                Path path = entry.getKey();
                Files.createDirectories(path.getParent());
                Files.writeString(path, entry.getValue(), StandardCharsets.UTF_8);
            }
            reload.run();
            test.run();
        } catch (AssertionError | RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            for (Path path : files.keySet()) {
                try {
                    byte[] original = originals.get(path);
                    if (original != null) {
                        Files.write(path, original);
                    } else {
                        Files.deleteIfExists(path);
                    }
                } catch (IOException ignored) {
                }
            }
            reload.run();
        }
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void durabilityConfigAndCache(GameTestHelper helper) {
        withConfigs(Map.of(DURABILITY_CFG, DURABILITY_TOML), BlockDurabilityConfig::reloadFromFile, () -> {
            checkEquals(50, BlockDurabilityConfig.getDurabilityCost(Blocks.IRON_ORE), "iron_ore exact cost");
            checkEquals(15, BlockDurabilityConfig.getDurabilityCost(Blocks.OAK_LOG), "oak_log tag cost");
            checkEquals(10, BlockDurabilityConfig.getDurabilityCost(Blocks.STONE), "stone default cost");
            checkEquals(50, BlockDurabilityConfig.getDurabilityCost(Blocks.IRON_ORE), "iron_ore cached cost");

            check(BlockDurabilityConfig.isToolBlacklisted(Items.CARROT_ON_A_STICK), "carrot_on_a_stick blacklisted");
            check(!BlockDurabilityConfig.isToolBlacklisted(Items.DIAMOND_PICKAXE), "diamond_pickaxe not blacklisted");
            check(CMYKDurabilityOverhaul.isToolBlacklisted(new ItemStack(Items.CARROT_ON_A_STICK)), "stack blacklist hit");
            check(!CMYKDurabilityOverhaul.isToolBlacklisted(new ItemStack(Items.DIAMOND_PICKAXE)), "stack blacklist miss");
            check(!CMYKDurabilityOverhaul.isToolBlacklisted(ItemStack.EMPTY), "empty stack not blacklisted");

            // 重载后缓存失效并读取新值
            Files.writeString(DURABILITY_CFG, DURABILITY_TOML.replace("minecraft:iron_ore=50", "minecraft:iron_ore=60"), StandardCharsets.UTF_8);
            BlockDurabilityConfig.reloadFromFile();
            checkEquals(60, BlockDurabilityConfig.getDurabilityCost(Blocks.IRON_ORE), "iron_ore cost after reload");
        });
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void tetraRequirementsAndCache(GameTestHelper helper) {
        withConfigs(Map.of(TETRA_CFG, TETRA_TOML), TetraToolConfig::reloadFromFile, () -> {
            ResourceLocation overworld = new ResourceLocation("minecraft", "overworld");
            ResourceLocation nether = new ResourceLocation("minecraft", "the_nether");

            TetraToolConfig.Requirement stone = TetraToolConfig.getRequirement(Blocks.STONE, overworld);
            check(stone != null, "stone should match forge:stone tag requirement");
            checkEquals(3.0f, stone.getMinEfficiency(), "stone minEfficiency");
            check(stone.hasModuleCheck() && stone.getRequiredModules().contains("pickaxe"), "stone requires pickaxe module");

            TetraToolConfig.Requirement log = TetraToolConfig.getRequirement(Blocks.OAK_LOG, overworld);
            check(log != null, "oak_log should match minecraft:logs tag requirement");
            check(log.isPreventBareHand(), "oak_log prevents bare hand");
            checkEquals(3.0f, log.getMinEfficiency(), "oak_log minEfficiency");

            check(!TetraToolConfig.hasSpecificRequirement(Blocks.DIRT, overworld), "dirt overworld has no specific requirement");
            check(TetraToolConfig.getRequirement(Blocks.DIRT, overworld) == TetraToolConfig.getDefaultRequirements(),
                    "dirt overworld falls back to default requirements");
            TetraToolConfig.Requirement dirtNether = TetraToolConfig.getRequirement(Blocks.DIRT, nether);
            check(dirtNether != null && dirtNether != TetraToolConfig.getDefaultRequirements(),
                    "dirt nether falls back to dimension requirement");
            checkEquals(2, dirtNether.getMinTier(), "nether minTier");

            check(TetraToolConfig.getRequirement(Blocks.STONE, overworld) == stone, "stone requirement cached instance");
            check(TetraToolConfig.getRequirement(Blocks.DIRT, nether) == dirtNether, "dimension requirement cached instance");
            check(TetraToolConfig.hasSpecificRequirement(Blocks.OAK_LOG, overworld), "hasSpecificRequirement logs");

            // 重载后缓存失效并读取新值
            Files.writeString(TETRA_CFG, TETRA_TOML.replace(
                    "minEfficiency = 3.0\nrequiredModules = [\"pickaxe\"]",
                    "minEfficiency = 4.0\nrequiredModules = [\"pickaxe\"]"), StandardCharsets.UTF_8);
            TetraToolConfig.reloadFromFile();
            TetraToolConfig.Requirement stoneAfter = TetraToolConfig.getRequirement(Blocks.STONE, overworld);
            check(stoneAfter != null && stoneAfter != stone, "stone requirement cache rebuilt after reload");
            checkEquals(4.0f, stoneAfter.getMinEfficiency(), "stone minEfficiency after reload");
        });
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void foodConfigAndReload(GameTestHelper helper) {
        withConfigs(Map.of(FOOD_CFG, FOOD_TOML), FoodConfig::reloadFromFile, () -> {
            FoodConfig.FoodProperty seeds = FoodConfig.getFoodProperty(Items.WHEAT_SEEDS);
            check(seeds != null, "wheat_seeds resolved by Item");
            checkEquals(2, seeds.getHunger(), "wheat_seeds hunger");
            checkEquals(1.5f, seeds.getSaturation(), "wheat_seeds saturation");
            checkEquals(40, seeds.getUseDuration(), "wheat_seeds useDuration");
            check(FoodConfig.getFoodProperty("minecraft:wheat_seeds") == seeds, "string lookup same instance");
            check(FoodConfig.getFoodProperty(Items.DIAMOND_PICKAXE) == null, "non-configured item returns null");

            Files.writeString(FOOD_CFG, FOOD_TOML.replace("useDuration = 40", "useDuration = 30"), StandardCharsets.UTF_8);
            FoodConfig.reloadFromFile();
            checkEquals(30, FoodConfig.getFoodProperty(Items.WHEAT_SEEDS).getUseDuration(), "useDuration after reload");
        });
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void seedEatingMixin(GameTestHelper helper) {
        withConfigs(Map.of(FOOD_CFG, FOOD_TOML), FoodConfig::reloadFromFile, () -> {
            ServerLevel level = helper.getLevel();

            ItemStack seeds = new ItemStack(Items.WHEAT_SEEDS);
            checkEquals(40, seeds.getUseDuration(), "wheat_seeds configured use duration");
            checkEquals(UseAnim.EAT, seeds.getUseAnimation(), "wheat_seeds eat animation");

            ItemStack stick = new ItemStack(Items.STICK);
            checkEquals(0, stick.getUseDuration(), "stick use duration unchanged");
            checkEquals(UseAnim.NONE, stick.getUseAnimation(), "stick animation unchanged");

            // 潜行不进入进食，保持原版种植行为
            FakePlayer sneaking = newFakePlayer(level);
            sneaking.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT_SEEDS));
            sneaking.setShiftKeyDown(true);
            Items.WHEAT_SEEDS.use(level, sneaking, InteractionHand.MAIN_HAND);
            check(!sneaking.isUsingItem(), "sneaking should not start eating");

            // 非潜行开始进食
            FakePlayer normal = newFakePlayer(level);
            normal.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT_SEEDS));
            Items.WHEAT_SEEDS.use(level, normal, InteractionHand.MAIN_HAND);
            check(normal.isUsingItem(), "non-sneaking should start eating");

            // 完成进食应用配置属性并消耗物品
            FoodData stats = normal.getFoodData();
            stats.setFoodLevel(10);
            stats.setSaturation(0.0f);
            ItemStack stack = new ItemStack(Items.WHEAT_SEEDS, 2);
            ItemStack result = Items.WHEAT_SEEDS.finishUsingItem(stack, level, normal);
            check(result == stack, "finishUsingItem returns same stack");
            checkEquals(1, stack.getCount(), "seed consumed");
            checkEquals(12, stats.getFoodLevel(), "seed hunger applied");
            checkClose(1.5f, stats.getSaturationLevel(), "seed saturation applied");
        });
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void foodEventHandlerOverrideAndCooldown(GameTestHelper helper) {
        withConfigs(Map.of(FOOD_CFG, FOOD_TOML), FoodConfig::reloadFromFile, () -> {
            ServerLevel level = helper.getLevel();
            FakePlayer player = newFakePlayer(level);
            FoodData stats = player.getFoodData();
            stats.setFoodLevel(10);
            stats.setSaturation(5.0f);

            // 模拟原版进食：面包 nutrition=5, saturationModifier=0.6
            // 注意 LivingEntity.eat 会消耗传入的 ItemStack，事件里的物品是进食前的副本
            ItemStack bread = new ItemStack(Items.BREAD);
            player.eat(level, bread.copy());
            checkEquals(15, stats.getFoodLevel(), "vanilla eat food level");
            checkClose(11.0f, stats.getSaturationLevel(), "vanilla eat saturation");

            check(!player.level().isClientSide(), "fake player is server side");
            check(org.cmyk.config.CommonConfig.ENABLE_FOOD_OVERRIDE.get(), "food override enabled");
            check(FoodConfig.getFoodProperty(Items.BREAD) != null, "bread configured");
            check(bread.getFoodProperties(player) != null, "bread has vanilla food properties");

            MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, bread, 32, bread));
            // 配置 bread: hunger=2, saturation=3.0, cooldown=100
            checkEquals(12, stats.getFoodLevel(), "overridden food level");
            checkClose(8.0f, stats.getSaturationLevel(), "overridden saturation");
            check(player.getCooldowns().isOnCooldown(Items.BREAD), "bread cooldown applied");
        });

        // 上限 clamp 测试
        withConfigs(Map.of(FOOD_CFG, FOOD_CLAMP_TOML), FoodConfig::reloadFromFile, () -> {
            ServerLevel level = helper.getLevel();
            FakePlayer player = newFakePlayer(level);
            FoodData stats = player.getFoodData();
            stats.setFoodLevel(10);
            stats.setSaturation(5.0f);
            ItemStack bread = new ItemStack(Items.BREAD);
            player.eat(level, bread.copy());
            MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, bread, 32, bread));
            checkEquals(20, stats.getFoodLevel(), "food level clamped to 20");
            checkClose(20.0f, stats.getSaturationLevel(), "saturation clamped to food level");
        });
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void breakSpeedRules(GameTestHelper helper) {
        withConfigs(Map.of(DURABILITY_CFG, DURABILITY_TOML, TETRA_CFG, TETRA_TOML), () -> {
            BlockDurabilityConfig.reloadFromFile();
            TetraToolConfig.reloadFromFile();
        }, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(BlockPos.ZERO);

            helper.setBlock(0, 0, 0, Blocks.STONE);
            BlockState stone = level.getBlockState(pos);
            FakePlayer player = newFakePlayer(level);
            player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);

            // 耐久不足一次消耗时不再阻止挖掘（扣除时按剩余耐久结算并损坏工具）
            ItemStack damagedPick = new ItemStack(Items.DIAMOND_PICKAXE);
            damagedPick.setDamageValue(damagedPick.getMaxDamage() - 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, damagedPick);
            PlayerEvent.BreakSpeed lowDurability = new PlayerEvent.BreakSpeed(player, stone, 8.0f, pos);
            MinecraftForge.EVENT_BUS.post(lowDurability);
            checkEquals(8.0f, lowDurability.getNewSpeed(), "low durability keeps break speed");

            // 新钻石镐满足 forge:stone 要求且耐久足够 => 速度保持
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            PlayerEvent.BreakSpeed validTool = new PlayerEvent.BreakSpeed(player, stone, 8.0f, pos);
            MinecraftForge.EVENT_BUS.post(validTool);
            checkEquals(8.0f, validTool.getNewSpeed(), "valid pickaxe keeps break speed");

            // 木棍效率 1 < 3 => 被 Tetra 要求拦截
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            PlayerEvent.BreakSpeed stickOnStone = new PlayerEvent.BreakSpeed(player, stone, 1.0f, pos);
            MinecraftForge.EVENT_BUS.post(stickOnStone);
            checkEquals(0.0f, stickOnStone.getNewSpeed(), "stick denied on stone");

            // 空手挖原木：preventBareHand => 拦截
            helper.setBlock(0, 0, 0, Blocks.OAK_LOG);
            BlockState logState = level.getBlockState(pos);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            PlayerEvent.BreakSpeed bareHandLog = new PlayerEvent.BreakSpeed(player, logState, 2.0f, pos);
            MinecraftForge.EVENT_BUS.post(bareHandLog);
            checkEquals(0.0f, bareHandLog.getNewSpeed(), "bare hand denied on log");

            // 原版斧头不是 Tetra 工具，preventBareHand 生效 => 拦截
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
            PlayerEvent.BreakSpeed axeOnLog = new PlayerEvent.BreakSpeed(player, logState, 8.0f, pos);
            MinecraftForge.EVENT_BUS.post(axeOnLog);
            checkEquals(0.0f, axeOnLog.getNewSpeed(), "non-tetra axe denied on log");

            // 无要求方块（泥土）：正常工具保持速度
            helper.setBlock(0, 0, 0, Blocks.DIRT);
            BlockState dirtState = level.getBlockState(pos);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SHOVEL));
            PlayerEvent.BreakSpeed shovelOnDirt = new PlayerEvent.BreakSpeed(player, dirtState, 8.0f, pos);
            MinecraftForge.EVENT_BUS.post(shovelOnDirt);
            checkEquals(8.0f, shovelOnDirt.getNewSpeed(), "valid shovel keeps break speed on dirt");

            // 黑名单工具（胡萝卜钓竿）在无 Tetra 要求方块上不受耐久限制
            ItemStack carrotStick = new ItemStack(Items.CARROT_ON_A_STICK);
            carrotStick.setDamageValue(carrotStick.getMaxDamage() - 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, carrotStick);
            PlayerEvent.BreakSpeed blacklisted = new PlayerEvent.BreakSpeed(player, dirtState, 4.0f, pos);
            MinecraftForge.EVENT_BUS.post(blacklisted);
            checkEquals(4.0f, blacklisted.getNewSpeed(), "blacklisted item bypasses durability gate");
        });
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void breakEventAndHurtCost(GameTestHelper helper) {
        withConfigs(Map.of(DURABILITY_CFG, DURABILITY_TOML), BlockDurabilityConfig::reloadFromFile, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(BlockPos.ZERO);
            helper.setBlock(0, 0, 0, Blocks.OAK_LOG);
            BlockState logState = level.getBlockState(pos);

            FakePlayer player = newFakePlayer(level);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
            BlockTracker.clearTargetBlock(player);

            MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, logState, player));
            check(BlockTracker.getTargetBlock(player) == Blocks.OAK_LOG, "target block tracked");

            // 无附魔：原木消耗 15
            ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
            boolean broken = axe.hurt(1, level.random, player);
            check(!broken, "hurt should be intercepted");
            checkEquals(15, axe.getDamageValue(), "log durability cost 15");
            check(BlockTracker.getTargetBlock(player) == null, "tracker cleared after hurt");

            // 铁矿石消耗 50，耐久 III 减免 30% => 35
            BlockTracker.setTargetBlock(player, Blocks.IRON_ORE);
            ItemStack pick3 = new ItemStack(Items.DIAMOND_PICKAXE);
            pick3.enchant(Enchantments.UNBREAKING, 3);
            pick3.hurt(1, level.random, player);
            checkEquals(35, pick3.getDamageValue(), "iron_ore 50 with unbreaking III => 35");

            // 默认消耗 10，耐久 I 减免 10% => 9
            ItemStack pick1 = new ItemStack(Items.DIAMOND_PICKAXE);
            pick1.enchant(Enchantments.UNBREAKING, 1);
            pick1.hurt(1, level.random, player);
            checkEquals(9, pick1.getDamageValue(), "default 10 with unbreaking I => 9");

            // 黑名单物品不拦截，走原版 hurt
            ItemStack carrot = new ItemStack(Items.CARROT_ON_A_STICK);
            boolean carrotResult = carrot.hurt(1, level.random, player);
            checkEquals(1, carrot.getDamageValue(), "blacklisted item uses vanilla hurt");
            check(!carrotResult, "blacklisted item not broken");

            // 剩余耐久小于消耗：仍按方块消耗正常结算，截断到 maxDamage（不为负）并返回损坏
            ItemStack low = new ItemStack(Items.DIAMOND_PICKAXE);
            int maxDamage = low.getMaxDamage();
            low.setDamageValue(maxDamage - 5);
            BlockTracker.setTargetBlock(player, Blocks.IRON_ORE);
            boolean lowBroken = low.hurt(1, level.random, player);
            check(lowBroken, "low durability settles full cost and reports broken");
            checkEquals(maxDamage, low.getDamageValue(), "low durability clamped to maxDamage (no negative durability)");
            check(BlockTracker.getTargetBlock(player) == null, "tracker cleared after exhaustion");

            // 剩余耐久恰好等于消耗（10 挖石头）：正常结算并返回损坏
            ItemStack exact = new ItemStack(Items.DIAMOND_PICKAXE);
            exact.setDamageValue(maxDamage - 10);
            BlockTracker.setTargetBlock(player, Blocks.STONE);
            boolean exactBroken = exact.hurt(1, level.random, player);
            check(exactBroken, "exact durability settles cost and reports broken");
            checkEquals(maxDamage, exact.getDamageValue(), "exact durability damage equals maxDamage");

            // 通过 hurtAndBreak 调用：损坏返回 true，由原版移除工具并触发回调
            ItemStack viaHurtAndBreak = new ItemStack(Items.DIAMOND_PICKAXE);
            viaHurtAndBreak.setDamageValue(maxDamage - 5);
            BlockTracker.setTargetBlock(player, Blocks.IRON_ORE);
            boolean[] callbackInvoked = {false};
            viaHurtAndBreak.hurtAndBreak(1, player, entity -> callbackInvoked[0] = true);
            check(viaHurtAndBreak.isEmpty(), "broken tool removed by vanilla hurtAndBreak");
            check(callbackInvoked[0], "onBroken callback invoked");
            check(BlockTracker.getTargetBlock(player) == null, "tracker cleared after broken hurt");
        });
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void tetraCompatAndCheckHandler(GameTestHelper helper) {
        withConfigs(Map.of(TETRA_CFG, TETRA_TOML), TetraToolConfig::reloadFromFile, () -> {
            check(TetraCompat.isTetraLoaded(), "tetra should be loaded in dev runtime");
            check(!TetraCompat.isTetraTool(new ItemStack(Items.DIAMOND_PICKAXE)), "vanilla pickaxe is not tetra tool");
            var tetraItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tetra", "modular_single"));
            check(tetraItem != null, "tetra modular_single item registered");
            check(TetraCompat.isTetraTool(new ItemStack(tetraItem)), "tetra modular item detected as tetra tool");

            ResourceLocation overworld = new ResourceLocation("minecraft", "overworld");
            TetraToolConfig.Requirement stoneReq = TetraToolConfig.getRequirement(Blocks.STONE, overworld);
            check(stoneReq != null, "stone requirement available");

            FakePlayer player = newFakePlayer(helper.getLevel());
            BlockState stone = Blocks.STONE.defaultBlockState();
            check(TetraToolCheckHandler.check(player, new ItemStack(Items.DIAMOND_PICKAXE), Blocks.STONE, stone, stoneReq) == null,
                    "diamond pickaxe passes stone check");
            check(TetraToolCheckHandler.check(player, ItemStack.EMPTY, Blocks.STONE, stone, stoneReq) != null,
                    "bare hand fails stone check");

            TetraToolConfig.Requirement logReq = TetraToolConfig.getRequirement(Blocks.OAK_LOG, overworld);
            check(logReq != null, "oak_log requirement available");
            check(TetraToolCheckHandler.check(player, ItemStack.EMPTY, Blocks.OAK_LOG, Blocks.OAK_LOG.defaultBlockState(), logReq) != null,
                    "bare hand fails log check");
        });
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void craftingTableFromDoubleHammer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ResourceLocation recipeId = new ResourceLocation("cmyk", "crafting_table_from_hammer");

        var recipe = level.getRecipeManager().byKey(recipeId).orElse(null);
        check(recipe instanceof ShapedRecipe, "recipe should load as crafting_shaped: " + recipeId);
        ShapedRecipe shaped = (ShapedRecipe) recipe;

        Ingredient hammerIngredient = shaped.getIngredients().get(0);
        Ingredient logIngredient = shaped.getIngredients().get(1);

        ItemStack ironHammer = buildDoubleHammer("basic_hammer/iron", "basic_handle/spruce");
        ItemStack stoneHammer = buildDoubleHammer("basic_hammer/stone", "basic_handle/oak");
        check(hammerIngredient.test(ironHammer), "iron double hammer matches");
        check(hammerIngredient.test(stoneHammer), "stone double hammer matches (any material)");
        check(!hammerIngredient.test(new ItemStack(Items.DIAMOND_AXE)), "vanilla axe does not match");
        check(!hammerIngredient.test(new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("tetra", "modular_double")))),
                "double headed item without head modules does not match");

        ItemStack[] display = hammerIngredient.getItems();
        check(display.length == 1 && display[0].is(ironHammer.getItem()), "display item present for recipe viewers");
        CompoundTag displayTag = display[0].getTag();
        check(displayTag != null, "display item carries nbt");
        check(displayTag.contains("double/handle") && displayTag.contains("double/basic_handle_material"),
                "display item has handle modules for model resolution");
        check(hammerIngredient.test(display[0].copy()), "display item matches the ingredient itself");

        // 客户端同步：自定义原料类型需要能完整往返
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        hammerIngredient.toNetwork(buffer);
        Ingredient synced = Ingredient.fromNetwork(buffer);
        check(synced instanceof TetraDoubleHammerIngredient, "ingredient serializes as cmyk:tetra_double_hammer");
        check(synced.test(stoneHammer), "synced ingredient still matches any material");
        check(synced.getItems().length == 1 && synced.getItems()[0].is(ironHammer.getItem()),
                "synced ingredient keeps the display item");

        check(logIngredient.test(new ItemStack(Items.OAK_LOG)), "oak log matches minecraft:logs");
        check(logIngredient.test(new ItemStack(Items.SPRUCE_LOG)), "spruce log matches minecraft:logs");

        FakePlayer player = newFakePlayer(level);
        TransientCraftingContainer container = new TransientCraftingContainer(new CraftingMenu(0, player.getInventory()), 1, 2);
        container.setItem(0, ironHammer);
        container.setItem(1, new ItemStack(Items.OAK_LOG));
        check(shaped.matches(container, level), "recipe matches hammer above log");
        ItemStack result = shaped.assemble(container, level.registryAccess());
        check(result.is(Items.CRAFTING_TABLE), "result is crafting table: " + result);

        container.setItem(0, new ItemStack(Items.OAK_LOG));
        container.setItem(1, ironHammer);
        check(!shaped.matches(container, level), "recipe requires hammer above log");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void craftingTableRecipeReplacement(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ResourceLocation vanillaId = new ResourceLocation("minecraft", "crafting_table");

        var recipe = level.getRecipeManager().byKey(vanillaId).orElse(null);
        check(recipe instanceof ShapedRecipe, "minecraft:crafting_table should be overridden by a shaped recipe");
        ShapedRecipe shaped = (ShapedRecipe) recipe;
        long filled = shaped.getIngredients().stream().filter(ingredient -> ingredient.getItems().length > 0).count();
        checkEquals(4L, filled, "new crafting table recipe has 4 ingredients");

        FakePlayer player = newFakePlayer(level);
        TransientCraftingContainer container = new TransientCraftingContainer(new CraftingMenu(0, player.getInventory()), 3, 3);
        // 图案 F A / I L
        container.setItem(0, new ItemStack(Items.FLINT));
        container.setItem(1, new ItemStack(Items.OAK_LOG));
        container.setItem(3, new ItemStack(Items.IRON_NUGGET));
        container.setItem(4, new ItemStack(Items.LEATHER));
        check(shaped.matches(container, level), "flint/log/nugget/leather layout matches");
        check(shaped.assemble(container, level.registryAccess()).is(Items.CRAFTING_TABLE), "new recipe outputs crafting table");

        var resolved = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, container, level).orElse(null);
        check(resolved != null && resolved.getId().equals(vanillaId),
                "recipe manager resolves minecraft:crafting_table for the new layout");

        // 原版四木板配方应不再产出工作台
        TransientCraftingContainer planks = new TransientCraftingContainer(new CraftingMenu(1, player.getInventory()), 3, 3);
        planks.setItem(0, new ItemStack(Items.OAK_PLANKS));
        planks.setItem(1, new ItemStack(Items.OAK_PLANKS));
        planks.setItem(3, new ItemStack(Items.OAK_PLANKS));
        planks.setItem(4, new ItemStack(Items.OAK_PLANKS));
        var plankRecipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, planks, level).orElse(null);
        check(plankRecipe == null || !plankRecipe.getResultItem(level.registryAccess()).is(Items.CRAFTING_TABLE),
                "vanilla 4 planks no longer craft a crafting table");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = TEMPLATE_NS, timeoutTicks = 200)
    public void tetraBleedingAffectsUndead(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack spear = buildSerratedSpear();
        check(spear.getItem() instanceof IModularItem, "modular_single should implement IModularItem");
        checkEquals(1, ((IModularItem) spear.getItem()).getEffectLevel(spear, ItemEffect.bleeding),
                "serrated spearhead grants bleeding level 1");

        FakePlayer player = newFakePlayer(level);
        BlockPos base = helper.absolutePos(new BlockPos(0, 1, 0));

        Zombie zombie = EntityType.ZOMBIE.create(level);
        check(zombie != null, "zombie created");
        zombie.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(zombie);

        Cow cow = EntityType.COW.create(level);
        check(cow != null, "cow created");
        cow.moveTo(base.getX() + 1.5, base.getY(), base.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(cow);

        // Tetra 原始流血判定为 30% 概率，循环调用直到命中，避免依赖随机结果
        for (int i = 0; i < 100 && !zombie.hasEffect(BleedingPotionEffect.instance); i++) {
            ItemEffectHandler.applyHitEffects(spear, zombie, player);
        }
        for (int i = 0; i < 100 && !cow.hasEffect(BleedingPotionEffect.instance); i++) {
            ItemEffectHandler.applyHitEffects(spear, cow, player);
        }

        check(zombie.hasEffect(BleedingPotionEffect.instance), "undead should receive bleeding");
        check(cow.hasEffect(BleedingPotionEffect.instance), "non-undead still receives bleeding");
        helper.succeed();
    }

    private static ItemStack buildDoubleHammer(String headVariant, String handleVariant) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tetra", "modular_double"));
        ItemStack stack = new ItemStack(item);
        IModularItem.putModuleInSlot(stack, "double/head_left", "double/basic_hammer_left", headVariant);
        IModularItem.putModuleInSlot(stack, "double/head_right", "double/basic_hammer_right", headVariant);
        IModularItem.putModuleInSlot(stack, "double/handle", "double/basic_handle", handleVariant);
        return stack;
    }

    // 带 serrated 强化（流血 I）的 Tetra 长矛，用于验证亡灵流血
    private static ItemStack buildSerratedSpear() {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tetra", "modular_single"));
        ItemStack stack = new ItemStack(item);
        IModularItem.putModuleInSlot(stack, "single/head", "single/spearhead", "spearhead/iron");
        IModularItem.putModuleInSlot(stack, "single/handle", "single/basic_handle", "basic_handle/iron");
        ItemModuleMajor.addImprovement(stack, "single/head", "spearhead/serrated", 1);
        return stack;
    }
}

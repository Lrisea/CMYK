# 更新日志

## 0.8.16.3

### 性能优化

- **BlockDurabilityConfig**
  - 方块耐久消耗按 `Block` 缓存（`ConcurrentHashMap`），重载配置时自动清空。
  - 工具黑名单在加载时解析为 `Set<Item>`，热路径直接按物品查询，不再查询注册表与拼接字符串。
- **TetraToolConfig**
  - 配置表改用 `ResourceLocation` 作为键，维度查询不再调用 `toString()`。
  - 新增按 `Block` 缓存的方块级要求匹配结果（包含"无匹配"哨兵），标签匹配只在缓存未命中时执行。
  - 配置重载时清空缓存，保证 `/reload` 后结果一致。
- **CMYKDurabilityOverhaul**
  - `BreakSpeed` / `LeftClickBlock` 中重复的 `hasSpecificRequirement` + `getRequirement` 合并为单次查询。
  - 使用 `blockState.getDestroySpeed` 替代 `defaultBlockState()` 获取硬度。
  - `lastDenyMessageTime` 改用 `ConcurrentHashMap`，并在玩家退出时清理，避免长期运行内存增长。
- **BlockTracker**
  - 目标方块映射改用 `ConcurrentHashMap`。
- **FoodConfig / FoodEventHandler / SeedsEatMixin**
  - 新增按 `Item` 解析的食物属性缓存 `getFoodProperty(Item)`。
  - 小麦种子判断改为 `stack.is(Items.WHEAT_SEEDS)`；高频调用的 `getUseDuration` / `getUseAnimation` 对非种子物品立即返回，不再查询注册表或拼接字符串。
- **TetraCompat / TetraToolCheckHandler**
  - 移除 Stream 遍历，改为普通循环，减少临时对象分配。

### 问题修复

- **修复标签匹配不生效**：`tagCosts` 与 `tagRequirements` 原先使用 `ForgeRegistries.BLOCKS.getDelegateOrThrow(block).is(TagKey)` 进行匹配，实际无法命中 `minecraft:logs`、`forge:stone` 等标签。现改为原版 `block.defaultBlockState().is(TagKey)`，标签消耗与标签挖掘要求均正常生效。

### 验证

- 使用 Forge GameTest 无头服务端自动化验证，9 项用例全部通过：
  - 耐久消耗（精确/标签/默认）、黑名单、配置重载与缓存重建
  - Tetra 方块/标签/维度要求匹配与缓存
  - 食物属性按物品查询与重载
  - 种子进食 Mixin（使用时长、动画、完成进食效果）
  - 食物冷却事件
  - 破坏速度规则（耐久不足、工具要求、`preventBareHand`、黑名单、无要求方块）
  - 破坏事件目标方块追踪与清理
  - `ItemStack.hurt` 耐久消耗 Mixin
  - Tetra 兼容加载与要求检查
- `./gradlew build --offline` 构建成功，产物：`cmyk-0.8.16.3.jar`。

### 兼容性说明

- 配置文件格式与既有行为保持不变。
- `preventBareHand` 仍会拦截非 Tetra 工具（例如原版斧头挖原木），黑名单仅跳过耐久门槛，不跳过 Tetra 挖掘要求。

# 更新日志

## 0.8.16.10

### 新增

- **原木破坏小贴士**：将原 KubeJS 实现迁入模组本体，新增 AuraTip 可选集成（`AuraTipCompat`、`LogBreakTipHandler`）。玩家在未获得任意原木前用不满足 Tetra 要求的工具尝试破坏原木时，弹出 `cmyk:log_tool_tip` 小贴士，提示需要合适的斧头（Tetra 斧）才能砍伐树木；小贴士冷却 10 秒，可通过 DELETE 键关闭；未安装 AuraTip 时不加载兼容类。
- **成就进度**：在原版 Minecraft 页签下新增“伐木伊始”（获得任意原木，`cmyk:obtain_log`）用于检测玩家是否已获得原木；新增“燧石探寻者”（获得燧石，`cmyk:flint_seeker`）与“斗牛士”（击杀牛，`cmyk:matador`），其中“伐木伊始”以“燧石探寻者”为前置，“斗牛士”为独立可选成就，不影响后续进度。

### 测试

- 新增成就树 GameTest，校验三个成就的加载与父子关系，GameTest 套件共 10 项。

## 0.8.16.9

### 变更

- **EMI 维度信息虚拟物品**：改为根据当前加载的维度自动生成无图标的虚拟物品（`DimensionEmiStack`），并在每个虚拟物品上注册动态读取目标维度与最低工具等级的 info 页面；移除固定的代表物品映射，未配置 `minTier` 的维度显示无工具等级限制。

## 0.8.16.8

### 变更

- 撤销 `0.8.16.6` 引入的 Tetra 双锤头工作台配方与原版工作台配方替换，移除自定义原料 `cmyk:tetra_double_hammer`、配方文件、注册代码及对应 GameTest，恢复原版工作台配方。

### 问题修复

- **维度挖掘等级限制**：`dimensionRequirements` 仅对具有硬度（`hardness > 0`）的方块生效，火焰、菌索等硬度为 0 的方块不再被维度要求拦截，可徒手点灭/破坏。
- **移除提示**：删除无法破坏方块时的动作栏提示及其冷却状态管理，仅保留阻止挖掘逻辑。

### 新增

- **EMI 集成**：新增 `CmykEmiPlugin` 与 `DimensionEmiStack`，根据当前加载的维度自动生成无图标的虚拟物品，并在虚拟物品上注册 EMI info 页面，描述文字动态读取配置中的目标维度与最低工具等级；`TetraToolConfig` 提供 `getDimensionRequirements()` 快照。EMI 为可选编译期依赖，未安装时不加载插件类。

## 0.8.16.7

### 问题修复

- **亡灵流血**：新增 `TetraBleedingUndeadMixin`，绕过 Tetra `ItemEffectHandler#applyHitEffects` 中硬编码的亡灵免疫，亡灵现在与非亡灵一样按 30% 概率、按效果等级获得流血，覆盖近战、横扫与投掷命中。
- Tetra 编译依赖升级至 6.17.1，`mutil` 同步升级至 6.3.0，注入点在 6.17.1 上保持不变。

### 测试

- GameTest 新增亡灵流血用例（僵尸与牛对照），套件共 9 项；移除 mixin 时该用例会失败，可防止行为回退。

## 0.8.16.5

### 问题修复

- **工具耐久耗尽处理**：挖掘时不再因剩余耐久低于单次消耗而阻止挖掘；剩余耐久小于方块消耗时仍按完整消耗结算并截断到耐久上限（不会出现负耐久），普通工具由原版 `hurtAndBreak` 正常损坏移除，Tetra 模块化工具到达自身损坏阈值（`maxDamage - 1`）后保留物品，可放回加工台修复。
- 同步更新 `README.md`、`CommonConfig` 与默认配置注释中的耐久行为说明。

## 0.8.16.4

### 功能修复

- **小麦种子进食**：非潜行右键进入进食，潜行时保持原版种植；`useDuration` 配置项现在生效（未配置或 ≤0 时回退 50 tick）。
- **食物属性覆写**：饱和度改为扣除原版实际增量（`nutrition * saturationModifier * 2`）后替换为配置值；饱食度限制在 `[0, 20]`、饱和度限制在 `[0, 饱食度]`；仅在服务端修改数值与冷却。
- **耐久附魔统一**：删除冲突的 `DurabilityEnchantmentMixin`，统一在 `ToolDurabilityMixin` 结算为每级减少 10% 耐久消耗（最高减免 90%，四舍五入，最低 1 点）。
- **Tetra 挖掘要求**：`defaultRequirements` 现在会作为最终回退生效，与配置注释中的优先级一致；`tagCosts` 改为有序匹配，默认配置将更具体的标签（深板岩矿、矿辞、原木）放在通用工具标签之前。
- **首次启动配置**：首次生成默认配置后立即解析生效；配置文件损坏时记录日志并回退默认值，不再残留旧缓存。

### 重构与清理

- **Tetra 兼容**：改为编译期调用 Tetra API（`ModularItem`、`ToolData`），移除全部反射逻辑。
- **Mixin 健壮性**：移除 `ToolDurabilityMixin` 的非线程安全静态递归标志，使用完整方法描述符并设置 `require = 1`，签名变化时启动即报错。
- **配置与资源**：移除未生效的 `defaultConfig/*.json` 遗留资源，将默认 TOML 内容同步为完整黑名单与方块/标签/工具要求；清理模板日志、空壳 `ClientModEvents`、未使用的 `resolveRequirement`，重命名配置重载监听方法。

### 测试与仓库

- 新增永久 GameTest 套件（8 项）并接入 GitHub Actions（push/PR 到 `main` 时运行 `runGameTestServer`），测试代码与测试结构不进入发布 JAR。
- 修复 `.gitignore` 编码（UTF-16 → UTF-8），移除 `bin/`、`.gradle/` 的版本跟踪。
- Release 工作流仅在推送 `v*.*.*` 标签时触发，校验标签与 `gradle.properties` 版本一致，并从 `CHANGELOG.md` 提取对应版本章节作为 Release 说明。
- 补全 `README.md` 使用与配置说明。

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

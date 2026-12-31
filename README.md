# CMYK Durability Overhaul

Minecraft Forge 1.20.1 模组（Forge 47.4.8+），面向 CMYK 整合包，提供配置驱动的工具耐久、Tetra 挖掘限制、食物属性覆写与小麦种子进食功能。

## 功能模块

- **工具耐久消耗**：挖掘方块时按配置扣除工具耐久（而非固定 1 点）；剩余耐久小于本次消耗时仍按完整消耗结算并截断到耐久上限，不会出现负耐久，普通工具由原版流程正常损坏，Tetra 模块化工具到达自身损坏阈值后保留物品以便在加工台修复；耐久附魔每级减少 10% 消耗（最高减免 90%，最低 1 点）。
- **Tetra 工具挖掘要求**：按方块、标签、维度限制可挖掘的工具（效率、工具等级、所需模块、禁止空手），不满足时阻止挖掘。安装了 EMI 时，会根据当前加载的维度自动生成无图标的虚拟物品，并在虚拟物品上注册动态读取维度与最低工具等级的 info 页面。
- **食物属性覆写**：按物品覆写食用后的饱食度、饱和度与冷却时间。
- **小麦种子进食**：非潜行右键食用小麦种子，潜行时保持原版种植行为；食用时长可配置。
- **原木破坏小贴士与成就**：安装 AuraTip 时，未获得任意原木前用不满足条件的工具尝试破坏原木会弹出小贴士；同时提供原版 Minecraft 页签下的“燧石探寻者”“斗牛士”“伐木伊始”成就。

## 环境要求

- Minecraft 1.20.1
- Forge 47.4.8 及以上
- Tetra 6.9.0 及以上（必需依赖）
- AuraTip（可选，用于原木破坏小贴士）

## 配置

配置文件位于 `config/cmyk/`，首次启动自动生成默认值，`/reload` 可重新加载自定义 TOML 配置。

### `config/cmyk/common.toml`

模块开关：

| 配置项 | 默认值 | 说明 |
|---|---|---|
| `modules.enableDurability` | `true` | 工具耐久消耗系统 |
| `modules.enableTetraToolCheck` | `true` | Tetra 工具挖掘限制 |
| `modules.enableFoodOverride` | `true` | 食物属性覆写 |
| `modules.enableSeedEating` | `true` | 小麦种子进食 |
| `modules.enableFoodCooldown` | `true` | 食物冷却（需要 `enableFoodOverride=true`） |

### `config/cmyk/customs/durability_costs.toml`

- `defaultCost`：未匹配方块时的默认耐久消耗（默认 `10`）
- `toolBlacklist`：不受耐久系统影响的物品列表（如 `minecraft:fishing_rod`）
- `blockCosts`：精确方块消耗，格式 `"modid:block_id=消耗值"`
- `tagCosts`：标签消耗，格式 `"modid:tag=消耗值"`；优先级 `blockCosts > tagCosts > defaultCost`，多个标签同时匹配时按列表从上到下优先

### `config/cmyk/customs/tetra_tool_requirements.toml`

优先级：`blockRequirements > tagRequirements > dimensionRequirements > defaultRequirements`。维度要求仅对具有硬度的方块生效，火焰、菌索等硬度为 0 的方块不受维度要求限制。

每个要求支持：

| 字段 | 说明 |
|---|---|
| `minEfficiency` | 最低挖掘效率，`0` 表示不检查 |
| `minTier` | 最低工具等级，`0` 表示不检查 |
| `requiredModules` | 所需模块列表，如 `["pickaxe"]` |
| `preventBareHand` | 是否禁止空手挖掘 |
| `denyMessage` | 拒绝时的提示消息 |

### `config/cmyk/customs/food_properties.toml`

按物品配置：

| 字段 | 说明 |
|---|---|
| `hunger` | 饱食度恢复值（整数） |
| `saturation` | 饱和度恢复值（小数） |
| `cooldown` | 食用后冷却 tick，可选，不设置则按原版营养值自动计算 |
| `useDuration` | 食用时长 tick，可选（用于小麦种子） |

## 构建与测试

```bash
# 构建模组（输出到 build/libs/）
./gradlew build

# 运行无头服务端 GameTest
./gradlew runGameTestServer
```

GameTest 位于 `src/main/java/org/cmyk/gametest/`，不会打包进发布 JAR；CI 会在推送到 `main` 或 PR 时自动运行。推送 `v*.*.*` 标签会触发 Release 工作流，按标签版本从 `CHANGELOG.md` 提取对应章节作为更新说明。

## 许可证

MIT

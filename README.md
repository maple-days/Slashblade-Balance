<p align="center">
  <a href="https://github.com/maple-days"><img src="https://github.com/maple-days.png?size=96" width="56" alt="Maple Days"></a>
</p>

<p align="center">
  <sub><b>Maple Days</b> · 《打脸日常》整合包工具 · Minecraft 1.12.2</sub>
</p>

# Slashblade Balance

拔刀剑的**平衡工作台**：把包里每一把刀的数值导成表格，再在游戏里直接调伤害配置。

为《打脸日常》而写——包里有 200 多把刀、20 多个附属，靠手感判断"这把太强"是不成立的。

## 它解决什么

做平衡时缺的从来不是"想法"，是**数字**：

- 哪把刀的攻击力超出了它所在的成本档位？
- 哪把刀又强又好拿（有配方、耐久还高）？
- 哪个附属整体偏高？

没有表的时候，这些问题只能靠玩——而玩两百把刀是不可能的。

## 命令

`/sbb`（客户端 / 单人 / 服务器都能用，带 Tab 补全）

服务端执行需要 **OP 等级 2**：`dump` 会写服务端磁盘、`cfg set` 会改服端难度配置。

| 子命令 | 说明 |
|---|---|
| `dump` | 导出 `config/slashbladebalance/blades.tsv` |
| `top [n]` | 聊天里列出攻击力前 n 名（默认 15） |
| `gui` | 打开平衡面板，直接调 difficulty 配置 |
| `cfg list` | 列出难度配置的键与当前值 |
| `cfg set <键> <值>` | 改一个键，伤害相关立即生效 |
| `cfg reload` | 重新从磁盘读配置 |

## 导出的列

```
display  item  meta  model  texture  baseAttack  maxDamage
soul  kill  saId  saClass  hasRecipe  recipeClass
```

`baseAttack` 来自刀 NBT 里的 `BaseAttackModifier`，`saClass` 是特殊攻击的实现类名，
`hasRecipe` 表示 `ForgeRegistries.RECIPES` 里有没有以它为止的配方。

`recipeClass` 现在会列出**全部**命中该产物的配方类（同一把刀常同时有觉醒 / 升级 / 自定义配方），
多值时用 `|` 连接，例如 `RecipeAwakeBlade|RecipeUpgradeBlade`。

## 平衡面板

`/sbb gui` 打开。一个键一行，`−` / `+` 步进，改完点「保存并应用」才写回配置——
避免手滑连点直接把存档数值改坏。

四个伤害键**热生效**（通过 `ArmorPiercing` / `DamageLimitter` 的 setter），其余写回后需重启，
面板上会标出来，不会给你“以为生效了”的假象。

## 一份典型的工作流

```
/sbb dump                 → 拿到 200 多把刀的数值
/sbb top 30               → 先看上限在哪
                          → 对照 hasRecipe 找“又强又好拿”的
/sbb gui                  → 调 DamageMultiplier 之类，边调边试
```

## 兼容性

| 项 | 值 |
|---|---|
| Minecraft | 1.12.2 |
| 加载器 | Forge 14.23.5.2847+ / Cleanroom |
| 前置 | SlashBlade（`required-after:flammpfeil.slashblade`） |
| 环境 | 客户端 + 服务端（`dump` 与 `top` 服务端也能跑，`gui` 仅客户端） |

## 构建

`libs/slashblade.jar` 需自行放入（编译期依赖，不入库）：

```bash
./gradlew build
# 产物：build/libs/Slashblade-Balance-<version>.jar
```

## 更新日志

**0.3.0** — 面板重写成原版控件

- 列表与滚动条改用原版 `GuiListExtended`（继承 `GuiSlot`），删掉约 90 行手写滚动条、手排按钮与拖动逻辑。
  滚轮、轨道、滑块、点击命中全部交给原版。
  （该文件总行数从 211 涨到 270 —— 手写逻辑没了，但列表与行改成了显式类，结构更清楚而不是更短。）
- 每行改为原版 `GuiTextField` 直接输入，**删掉 `-` / `+` 步进按钮**（`Shift ×10` 一并移除）；
  非法值输入时当场标红，不用等点保存才知道写错。
- `Enter` = 保存并应用；点空白处输入框失焦。
- ⚠️ **交互变更**：面板不再有步进按钮。改用输入框的理由是 `DamageLimit` / `DamageAPLimit`
  用 `-1` 表示"不限制"，线性滑条无法表达，而输入框对全部 8 个键都成立。
- 不再重建整个界面实例：`Entry` 不是按钮，原地刷新即可，反馈天然保留。

**0.2.0** — 修缺陷，不加功能

> 按 SemVer 这是 MINOR 而不是 PATCH：其中两处是**不兼容变更**（见 ⚠️ 标记）。
> 0.y.z 阶段不兼容变更递增 MINOR，不动 MAJOR。

- ⚠️ **`recipeClass` 改为可多值**：同一把刀常同时有觉醒 / 升级 / 自定义配方，现在全部列出、用 `|` 连接。
  解析方若按"一个类名"处理需相应修改。
- **命令权限 `0 → 2`**（硬化，不是行为变更）：只影响"没装本 mod 的玩家走服务端命令"这条路径。
  装了 mod 的客户端由 `ClientCommandHandler` 拦截并本地执行，而 `EntityPlayer` 继承 `Entity.canUseCommand`
  （恒 `return true`），所以单人存档即使没开作弊、`/sbb` 行为也不变。
- `dump` 在专用服务器上崩溃：`BladeDump.file()` 用了客户端专属的 `Minecraft.getMinecraft()`，
  且抛的是 `NoClassDefFoundError`（Error），命令外层 `catch (Exception)` 接不住。改用 `Loader.getConfigDir()`，路径不变。
- 面板的「保存并应用」/「重载」反馈不再丢失（原先切换到新实例时把 `status` 清空了，失败原因也没显示）。
- 面板按住 Shift 时步进 ×10（百分比语义的键靠 ±1 太慢）。
- 配置写入失败不再中断整批保存，改为逐键报告。

## 许可

MIT

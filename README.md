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

## 许可

MIT

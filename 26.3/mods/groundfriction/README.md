# 地面摩擦（GroundFriction）1.0.0

Minecraft 26.3 / Fabric Loader 0.20.1 / Java 25。与「工作台炸弹」互不影响，可同时装。

## 功能



* 把所有方块的地面摩擦统一改成设定值，**玩家、所有生物、掉落物一致生效**。

* 默认 **0.999**：几乎不减速，走上两步就滑出去很远。

* 数值语义：摩擦是 "每 tick 保留的速度比例"。原版地面 0.6，冰 0.98，1.0 完全不减速。**数值越大越滑**。

* 脚下方块原有的特殊摩擦差异（冰、黏液块等）会被统一覆盖，这是 "所有生物掉落物都一样" 的必然结果。

* 默认开启，进游戏即生效；`/friction off` 立刻恢复原版。

## 指令



| 指令                     | 说明                          |
| ---------------------- | --------------------------- |
| `/friction 0.999`      | 设置摩擦值，范围 0.000–1.000，最多三位小数 |
| `/friction on` / `off` | 启用 / 停用（停用后恢复原版方块摩擦）        |
| `/friction status`     | 查看当前状态与数值                   |

输入四位小数（如 `1.2345`）会被拒绝；超范围（如 `1.5`）也会被拒绝并提示。指令改完立即生效并写回配置。

## 配置文件

`config/groundfriction.json`



```
{
  "friction": 0.999,
  "enabled": true
}
```

## 安装位置



* 模组：`mc-26.3\.minecraft\versions\26.3-Fabric\mods\groundfriction-1.0.0.jar`

* 配置：`mc-26.3\.minecraft\versions\26.3-Fabric\config\groundfriction.json`

## 实现方式

逐个改实体类的方案容易漏，这里用三处注入兜底，都只读一个全局数值：



1. `Block#getFriction()` 返回值改写 —— 覆盖任何走方块摩擦的实体（掉落物、船、矿车等）。

2. `LivingEntity#handleRelativeFrictionAndCalculateMovement` 的摩擦入参改写 —— 玩家和所有生物，即使脚下方块自写覆写了摩擦也照样滑。

3. `ItemEntity#tick` 里对 `Block.getFriction()` 的调用重定向 —— 掉落物。

客户端与服务端都加载（`environment: "*"`），避免只改服务端造成位置来回抖动。

## 已做过的验证



* 无头服务端（26.3 + Fabric，与工作台炸弹同时加载）：两个模组均正常加载，Mixin 无报错，`Done` 正常。

* RCON：`/friction status`、`/friction 0.98`、`0.999`、`off`、`on` 均返回预期；`1.2345` 与 `1.5` 被正确拒绝；配置文件被正确写入。

* 召唤猪（LivingEntity 类加载）、`loot spawn` 生成掉落物（ItemEntity 类加载）均无注入异常。

* 客户端（真实启动到主菜单）：两个模组同时加载，`LWJGL 3.4.3-snapshot`、`Created window`、`Sound engine started`，无 Mixin 报错。

未能在无头环境验证的部分：滑动距离手感的实际数值表现，需要进游戏体验。

## 进游戏验收



1. 站在石头 / 泥土上走两步然后松手，应滑出很远才停（原版大约 1 格内停住）。

2. `/friction 0.6` 立刻变成原版手感；`/friction 0.999` 再切回极滑。

3. 扔一个物品出去，掉落物也应滑很远，和玩家一致。

4. `/friction off` 后一切恢复原版（包括冰面的原有差异）。
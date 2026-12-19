# 全体加速（SpeedBoost）1.0.0

Minecraft 26.3 / Fabric Loader 0.20.1 / Java 25。与「工作台炸弹」「地面摩擦」互不影响，可同时装。

## 功能

- 给**所有生物**（玩家、怪物、动物、村民……）的移动速度挂一个属性修饰符，默认 **+20%**，等同药水「速度 I」。
- 用属性修饰符而不是药水效果：不占用效果栏、牛奶洗不掉、死亡重生后依旧有效。
- 掉落物、箭矢、经验球这类没有 `Attributes.MOVEMENT_SPEED` 的实体不受影响（它们本来就没有"移动速度"属性）。
- 默认开启，进游戏即生效；`/speedboost off` 立刻恢复原速。

## 指令

| 指令 | 说明 |
| --- | --- |
| `/speedboost 0.2` | 设置加成比例，0–10，最多两位小数。0.2 = 速度 I（×1.2），1 = 翻倍 |
| `/speedboost on` / `off` | 启用 / 停用 |
| `/speedboost status` | 查看当前状态与加成 |

输入三位小数（如 `0.255`）会被拒绝；超范围（如 `11`）也会被拒绝。指令改完立即生效并写回配置。

## 配置文件

`config/speedboost.json`

```json
{
  "speedBonus": 0.2,
  "enabled": true
}
```

## 安装位置

- 模组：`mc-26.3\.minecraft\versions\26.3-Fabric\mods\speedboost-1.0.0.jar`
- 配置：`mc-26.3\.minecraft\versions\26.3-Fabric\config\speedboost.json`

## 实现方式

`AttributeModifier(id = speedboost:bonus, amount = 0.2, operation = ADD_MULTIPLIED_TOTAL)` 挂到 `Attributes.MOVEMENT_SPEED` 上。

两个挂载点，都只查一次 map，命中即返回：

1. `LivingEntity` 构造完成（`<init>` TAIL）——新生成的生物、刚登入的玩家立刻带上，不依赖实体 tick。
2. `LivingEntity#tick` HEAD 补挂——覆盖存档里已存在的生物，以及修饰符被其它逻辑清掉的情况。

客户端与服务端都加载，属性值会同步给客户端，不会出现只有一边加速导致的拉扯。

## 已做过的验证

- 无头服务端（与工作台炸弹、地面摩擦同时加载）：三个模组均正常加载，Mixin 无报错，`Done` 正常。
- 数值验证（用原版 `attribute` 指令读实际移速，猪的基础值是 0.25）：
  - 默认 +0.2 → 读数 **0.3**（×1.2，正确）
  - `/speedboost 1` 后新召唤 → **0.5**（×2，正确）
  - `/speedboost off` 后新召唤 → **0.25**（完全恢复，正确）
  - 修饰符 id `speedboost:bonus` 存在，值 0.2
- 指令边界：`0.255`（三位小数）、`11`（超范围）均被拒绝；配置文件写入正确。
- 客户端真实启动到主菜单：三个模组同时加载，`Created window`、`Sound engine started`，无 Mixin 报错。

需要说明：无玩家在线时服务端不会 tick 生物，所以"已经存在的生物"靠 tick 补挂这一点只能在真机里看到；新生成生物（构造挂载）已在无头环境验证通过。

## 进游戏验收

1. 进世界后跑两步，明显比原版快；怪物追人也会更快。
2. `/speedboost status` 显示 +20.00%；`/speedboost 1` 后变成明显翻倍，`/speedboost off` 立刻回原速。
3. 喝牛奶、死亡重生后加速仍在（因为它不是药水效果）。
4. 存档里早就存在的动物：走到附近（进入加载与 tick）后也会带上加速。

## 已知问题
1. 苦力怕爆炸后可以白嫖效果

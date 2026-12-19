# TNT 世界（tntdig）

Minecraft **26.3 Fabric** 模组，一个 jar 内含两套可独立开关的玩法：

1. **破方块生成 TNT**：玩家每破坏一个方块，就在被破坏方块的位置生成一个已点燃的 TNT。
2. **全员苦力怕**：所有生物（烈焰人、末影龙除外）获得苦力怕行为——发现玩家后自动追踪，靠近后停下、嘶嘶响、膨胀，最后自爆。

## 安装

把 `dist/tntdig-1.0.0.jar` 放进对应实例的 `mods` 目录。

- 单人客户端：`<实例目录>/mods/`
- 多人服务器：服务端也必须安装同一个 jar，否则服务器端不会生成 TNT，也不会给生物加行为。

本工作区的客户端已经放好：

```
E:\aiworkspace\mcdigtnt\mc-26.3\.minecraft\versions\26.3-Fabric\mods\tntdig-1.0.0.jar
```

前置：Fabric Loader 0.20.1、Java 25。模组不依赖 Fabric API。

## 配置

首次启动生成 `config/tntdig.json`。改完可用 `/tntdig reload` 重载；用指令开关会自动写回文件。

```json
{
  "breakTnt": {
    "enabled": true,
    "fuseTicks": 80,
    "includeCreative": true
  },
  "creeperAll": {
    "enabled": true,
    "detectRange": 32.0,
    "triggerRange": 3.0,
    "escapeRange": 7.0,
    "fuseTicks": 30,
    "explosionPower": 3.0,
    "chaseSpeed": 1.0,
    "trackCreativePlayers": true,
    "excludedEntities": ["minecraft:blaze", "minecraft:ender_dragon"]
  }
}
```

| 字段 | 默认 | 说明 |
|---|---|---|
| `breakTnt.enabled` | `true` | 破方块生成 TNT 总开关 |
| `breakTnt.fuseTicks` | `80` | TNT 引信，80 tick = 4 秒；`0` 为破方块立刻爆 |
| `breakTnt.includeCreative` | `true` | 创造模式破坏方块是否也生成 TNT |
| `creeperAll.enabled` | `true` | 全员苦力怕总开关 |
| `creeperAll.detectRange` | `32.0` | 发现玩家的最大距离（格） |
| `creeperAll.triggerRange` | `3.0` | 进入该距离且能看到玩家时开始引爆前摇 |
| `creeperAll.escapeRange` | `7.0` | 玩家拉开到该距离、或失去视线时取消引信 |
| `creeperAll.fuseTicks` | `30` | 引爆前摇，30 tick = 1.5 秒（与原版苦力怕一致） |
| `creeperAll.explosionPower` | `3.0` | 爆炸威力，3.0 为原版苦力怕 |
| `creeperAll.chaseSpeed` | `1.0` | 追踪移动速度倍率 |
| `creeperAll.trackCreativePlayers` | `true` | 是否把创造模式玩家当目标 |
| `creeperAll.excludedEntities` | 烈焰人、末影龙 | 额外排除的生物 ID；这两项在代码里也会强制排除 |

## 指令

需要 OP / 单人作弊权限：

```
/tntdig status              查看当前开关、参数
/tntdig reload              重新读取 config/tntdig.json
/tntdig tnt on|off          开关破方块生成 TNT
/tntdig creeper on|off      开关全员苦力怕
```

## 行为细节

### 破方块生成 TNT

- 注入点是 `ServerPlayerGameMode#destroyBlock`，只有真正破坏成功（返回 `true`）才触发。
- 生成位置是方块底部中心 `(x+0.5, y, z+0.5)`，与原版点燃 TNT 方块一致。
- 生成的 TNT 拥有者记为破坏方块的玩家，引信从配置值开始，并播放 `TNT_PRIMED` 音效。
- 只响应玩家破坏，不响应爆炸、命令 `/setblock`、生物破坏等非玩家途径。

### 全员苦力怕

- 通过 `Mob#tick` 给每个生物懒安装一个优先级 `0` 的 Goal；同一个生物只安装一次。
- 目标选择同维度最近的玩家（忽略旁观者；是否忽略创造玩家由 `trackCreativePlayers` 决定）。
- 进入 `triggerRange` 且 `hasLineOfSight` 为真时停下、播放 `CREEPER_PRIMED`、冒烟并开始引信。
- 引信期间玩家跑出 `escapeRange` 或躲到掩体后，引信取消并重置。
- 引信结束调用 `ServerLevel#explode(..., ExplosionInteraction.MOB)`，威力取配置，随后 `discard()` 移除生物。
- 强制排除：苦力怕本身（避免原版行为叠加）、烈焰人、末影龙；`excludedEntities` 可再加别的生物 ID。

## 构建

不需要 Gradle/Loom，直接用 JDK 25 编译：

```powershell
E:\aiworkspace\mcdigtnt\tntdig\build.ps1
```

产物：`E:\aiworkspace\mcdigtnt\tntdig\dist\tntdig-1.0.0.jar`

编译依赖在 `C:\Temp\mcjar\mc.jar` 与 `C:\Temp\mcjar\lib\*`（与 `26.3-Fabric.jar` 同版本）。

## 已验证

- 26.3 + Fabric Loader 0.20.1 无头测试服可正常加载，无 mixin 报错，`/tntdig status` 正常。
- 假玩家调用真实 `ServerPlayerGameMode#destroyBlock`：破坏成功后在原地生成了 TNT。
- 测试牛在 32 格内会向目标移动，进入 3 格后引爆并消失；服务端无异常。
- 客户端 jar 中 `ServerPlayerGameMode`、`Commands`、`Mob` 均存在，三个 mixin 目标类齐全。

## 已知限制

- 追踪使用原版 `PathNavigation`：鱼、飞行生物等特殊移动方式的生物可能追得不理想，但靠近后仍会引爆。
- 只对已经被服务端 tick 的生物生效；已经生成但区块未加载的生物，加载后下一次 tick 会安装行为。
- 修改 `excludedEntities` 只影响之后新加载/新生成的生物，已安装行为的生物需要重新加载。
- 爆炸遵循服务端 `mobGriefing` 规则；`mobGriefing=false` 时不会破坏地形，但仍会对实体造成伤害。
- 破方块生成的 TNT 会正常爆炸并破坏地形，建议先备份世界。

## 目录

```
tntdig/
├─ build.ps1
├─ src/main/java/tntdig/
│  ├─ TntDigMod.java
│  ├─ TntDigConfig.java
│  ├─ TntOnBreak.java
│  ├─ CreeperBehavior.java
│  ├─ CreeperBehaviorGoal.java
│  ├─ command/TntDigCommand.java
│  └─ mixin/
│     ├─ ServerPlayerGameModeMixin.java
│     ├─ MobCreeperMixin.java
│     └─ CommandsMixin.java
├─ src/main/resources/
│  ├─ fabric.mod.json
│  └─ tntdig.mixins.json
└─ dist/tntdig-1.0.0.jar
```

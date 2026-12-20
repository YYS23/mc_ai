# HurtTP（受伤随机传送）

面向 **Minecraft 26.4 / 26.4.1（Paper）**（`api-version: '26.4'`，基于 API `26.4.build.71-alpha` 编译，Java 25）的插件：玩家每次受到有效伤害后，异步随机传送到安全坐标，并有概率跨维度或传送到高空。

## 核心规则

* **触发条件**：
  * 监听 `EntityDamageEvent`（`MONITOR` 优先级，`ignoreCancelled = true`）。
  * 忽略旁观者模式（`SPECTATOR`）及已被取消的事件。
  * 忽略最终伤害 `<= 0` 的事件（如盾牌完全格挡、雪球击退），可通过 `ignore-zero-damage` 开关。
  * 火焰、中毒、凋零、岩浆、摔落等各类持续或瞬时伤害均会触发。
  * 延迟 1 tick 执行并检查 `isDead()`：直接致死时不传送；触发不死图腾保命时仍会传送。
  * 默认无冷却（`cooldown-ticks: 0`）；同一玩家在异步区块加载尚未完成期间会通过 `pendingTeleports` 去重，避免连续受伤引发区块风暴。
  * 默认在传送前与传送成功后将 `fallDistance` 清零（`reset-fall-distance: true`），避免携带原有摔落高度。
* **维度随机池与末地解锁**：
  * 通过 `World.getKey()`（`minecraft:overworld`、`minecraft:the_nether`、`minecraft:the_end`）动态解析维度，并在未匹配时回退到 `World.Environment`，适配 Paper 26.4 / 26.4.1 的 `world/dimensions/minecraft/` 目录结构。
  * **末地解锁前**：随机池仅包含主世界与下界；每次传送 **90%** 留在当前维度，**10%** 前往另一维度。
  * **末地解锁后**：随机池包含主世界、下界、末地；每次传送 **90%** 留在当前维度，**10%** 在另外两个维度间平分（各 **5%**）。
  * **解锁触发与持久化**：监听 `PlayerChangedWorldEvent`、`PlayerJoinEvent` 并在插件启用时检查在线玩家；任一玩家进入末地即永久解锁，状态写入 `plugins/HurtTP/data.yml`（记录 `end-unlocked`、`unlocked-by`、`unlocked-at`），默认全服广播。
* **坐标范围与安全寻点**：
  * 默认全图范围 `±29,999,984`，同时受目标维度 `WorldBorder` 约束并默认内缩 `16` 格。
  * 全程使用 `World.getChunkAtAsync` 异步加载区块与 `Entity.teleportAsync` 异步传送，默认最多尝试 `24` 个区块、每区块采样 `4` 个坐标。
  * 避开危险方块：`LAVA`、`FIRE`、`SOUL_FIRE`、`MAGMA_BLOCK`、`CACTUS`、`CAMPFIRE`、`SOUL_CAMPFIRE`、`POWDER_SNOW`、`SWEET_BERRY_BUSH`、`WITHER_ROSE`。
  * **主世界**：使用 `MOTION_BLOCKING` 高度图寻找地表，默认允许水面落点（`allow-water: true`）。
  * **下界**：在 `nether-min-y` ~ `nether-max-y`（默认 `31` ~ `120`）范围内随机挑选非基岩洞穴安全落点，避开基岩顶层。
  * **末地**：在实体固体方块上寻点；若多次重试均命中虚空且 `end-fallback-platform-enabled: true`，则在最后加载的区块内生成 `3×3` 临时平台（默认黑曜石，`Y=64`）。若主世界/下界耗尽全部重试仍未找到安全点，同样在最后已加载区块内生成 `3×3` 临时平台兜底。
* **高空彩蛋规则**：
  * 仅在**非下界维度**（主世界、末地）生效；独立 **5%** 概率在安全落点脚下 `Y` 基础上 **`+100`**。
  * 不附加缓降或免摔保护；默认不截断建筑高度上限（`high-sky-clamp-max-height: false`）。
* **坐标提示**：
  * 传送成功后在经验条上方（ActionBar）显示 `§a{dimension} §fX: {x}  Y: {y}  Z: {z}`，默认持续 `40` ticks（`2` 秒）。
  * 通过玩家级 token 控制清除任务，防止连续传送时旧定时任务误清最新坐标。

## 命令与权限

| 命令 | 说明 |
|---|---|
| `/hurttp` 或 `/hurttp status` | 查看末地解锁状态、当前维度池、概率与半径配置 |
| `/hurttp reload` | 重载 `config.yml` 与 `data.yml` |
| `/hurttp unlock` | 手动解锁末地维度池 |
| `/hurttp lock` | 重新锁定末地（随机池仅保留主世界与下界） |

权限节点：`hurttp.admin`（默认 `op`）。

## 配置文件说明 (`config.yml`)

| 配置项 | 默认值 | 说明 |
|---|---|---|
| `other-dimension-chance` | `0.10` | 前往其他维度的总概率（`0.0` ~ `1.0`） |
| `high-sky-chance` | `0.05` | 高空传送概率（下界不适用） |
| `high-sky-offset` | `100` | 高空附加高度（基于安全落点脚下 `Y`） |
| `high-sky-clamp-max-height` | `false` | 是否将高空 `Y` 限制在世界建筑上限内 |
| `max-radius` | `29999984` | 最大随机坐标半径（受 `WorldBorder` 约束） |
| `border-margin` | `16` | 距离 `WorldBorder` 边界的内缩格数 |
| `max-attempts` | `24` | 每次传送最多异步加载的候选区块数 |
| `samples-per-chunk` | `4` | 每个已加载区块内最多采样的坐标数 |
| `cooldown-ticks` | `0` | 传送冷却（tick，`0` 为无冷却） |
| `reset-fall-distance` | `true` | 传送前/后是否清零掉落距离 |
| `ignore-zero-damage` | `true` | 是否忽略最终伤害 `<= 0` 的事件 |
| `allow-water` | `true` | 主世界是否允许水面落点 |
| `nether-min-y` / `nether-max-y` | `31` / `120` | 下界洞穴安全寻点 `Y` 范围 |
| `end-fallback-platform-enabled` | `true` | 末地多次寻空后是否生成 `3×3` 临时平台 |
| `end-fallback-platform-y` | `64` | 末地临时平台 `Y` 坐标 |
| `end-fallback-platform-material` | `OBSIDIAN` | 临时平台方块材质（需为固体方块） |
| `broadcast-end-unlock` | `true` | 首次解锁末地时是否全服广播 |
| `end-unlock-message` | `§6[HurtTP] ...` | 末地解锁广播文案，支持 `{player}` |
| `actionbar-enabled` | `true` | 传送后是否显示 ActionBar 坐标 |
| `actionbar-duration-ticks` | `40` | ActionBar 持续时间（tick，`40` = 2 秒） |
| `actionbar-format` | `§a{dimension} §fX: {x}  Y: {y}  Z: {z}` | 支持 `{dimension}`、`{world}`、`{x}`、`{y}`、`{z}` |
| `dimension-names` | `主世界` / `下界` / `末地` | 各维度显示名称 |
| `debug` | `false` | 是否在控制台输出调试日志 |

## 目录结构

```text
mc_hurt_tp/
├─ build.ps1                          # 本地 JDK 25 编译打包脚本
├─ build.bat                          # 双击调用 build.ps1 的批处理入口
├─ README.md
├─ dist/
│  └─ HurtTP-1.0.0.jar                # 编译产物
└─ src/main/
   ├─ resources/
   │  ├─ plugin.yml
   │  └─ config.yml
   └─ java/com/yys/hurttp/
      ├─ HurtTpPlugin.java            # 插件入口
      ├─ ConfigManager.java           # 配置加载与校验
      ├─ EndUnlockManager.java        # 末地解锁状态持久化与广播
      ├─ EndUnlockListener.java       # 末地进入监听
      ├─ DamageListener.java          # 受伤/死亡/退出事件监听
      ├─ TeleportService.java         # 维度选择、异步寻点、高空与 ActionBar
      └─ HurtTpCommand.java           # /hurttp 管理命令与补全
```

## 构建与部署

项目无需 Maven / Gradle，直接调用本地 JDK 25 与服务端 `libraries/` 目录编译。

* **环境要求**：JDK 25（脚本默认查找 `C:\Program Files\Java\jdk-25.0.5.0.3\bin\`，不存在时回退至 `PATH`）及已完成首次启动拉取依赖的 Paper 26.4 / 26.4.1 目录（默认 `E:\aiworkspace\26.4paper`）。
* **执行构建**：双击 `build.bat`，或在 PowerShell 中运行：

  ```powershell
  powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
  ```

  如需指定其他服务端目录或版本号：

  ```powershell
  .\build.ps1 -PaperDir "D:\servers\paper-26.4" -Version "1.0.0"
  ```

* **输出位置**：`dist\HurtTP-1.0.0.jar`（脚本不会自动复制到服务端 `plugins\` 目录）。
* **部署**：将 `dist\HurtTP-1.0.0.jar` 手动放入 `E:\aiworkspace\26.4paper\plugins\`（或 Paper 26.4.1 服务端的 `plugins\` 目录）并重启服务端，首次启动会自动生成 `plugins\HurtTP\config.yml`。

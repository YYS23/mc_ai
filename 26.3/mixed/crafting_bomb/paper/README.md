# 工作台炸弹 · Paper 版（1.1.0）

Paper 26.3 专用插件。**只对指定玩家生效**：名单里的玩家打开工作台界面超过设定时间，就以他的身体中心爆炸（威力等同闪电苦力怕）。名单外的人完全不受影响。

## 安装

1. 把 `dist\CraftBombPaper-1.1.0.jar` 放进服务端 `plugins\`。
2. 重启服务端，控制台应出现 `[CraftBombPaper] Enabling CraftBombPaper v1.1.0`。
3. 进游戏（需要 OP）执行：

```
/craftbomb player add <你的名字>
```

`/craftbomb status` 能看到名单。配置也会同步写进 `plugins\CraftBombPaper\config.yml` 的 `players`。

## 指令（默认仅 OP）

| 指令 | 说明 |
| --- | --- |
| `/craftbomb status` | 查看全部参数与生效名单 |
| `/craftbomb delay 2.8` | 打开界面多少秒后爆炸，0.1–60，只支持一位小数 |
| `/craftbomb power 6.0` | 威力，0–100 |
| `/craftbomb cooldown 5.0` | 爆炸后冷却秒数，0–60 |
| `/craftbomb toggle` | 开 / 关 |
| `/craftbomb player add <名字>` | 加入生效名单（也接受 `/craftbomb player <名字>`） |
| `/craftbomb player remove <名字>` | 移出名单 |
| `/craftbomb player list` | 列出名单 |
| `/craftbomb player clear` | 清空名单 |
| `/craftbomb reload` | 重读 config.yml |

输入两位小数（如 `3.14`）会被拒绝。

## 配置文件

`plugins\CraftBombPaper\config.yml`，默认值与模组一致：

```yaml
delaySeconds: 2.8
power: 6.0
cooldownSeconds: 5.0
fire: false
enabled: true
players: []
```

## 客户端模组（可选，只影响界面）

`dist\工作台炸弹-client-1.1.0.jar` 装在**那个玩家的 Fabric 客户端**里，唯一作用是隐藏工作台界面右上角的配方书按钮。

- 不要装到服务端；`environment: client`，装上去也不会加载。
- 如果客户端 `mods` 里还有旧的通用版 `工作台炸弹-1.0.x.jar`，要先删掉，否则同 id 冲突。
- 其他人没装，仍能看到配方书按钮，也能正常用配方书——他们本来就不会被炸。

## 与 Fabric 模组的差异

1. **服务端拦不住配方书**。26.3 的 `PlayerRecipeBookClickEvent` 不可取消，API 也没有 `setRecipeBookEnabled`，所以“按配方自动摆放”只能靠客户端模组隐藏按钮，插件不做处理。
2. **插件爆炸不受 `mobGriefing` 影响**。Bukkit 的爆炸没有生物实体作为来源，服务器就算关了生物破坏，方块照样会被炸。
3. 控制台日志里的中文可能显示成 `??????`，这是本机系统代码页 1252 导致的 stdout 编码问题，游戏内聊天和指令返回正常。

## 已验证

用 `java -jar paper-26.3-262.jar --nogui` 无头启动两次：

- 插件正常加载、`/craftbomb status` 返回正确
- `/craftbomb delay 3.14` 被拒绝
- `/craftbomb player add Notch` 写入配置，`remove` 后清空，`config.yml` 注释保留
- RCON `stop` 正常关闭，无报错

未验证：真实玩家打开工作台超时爆炸（需要真人客户端）。

## 源码与构建

- 源码：`paper\src\main\java\craftbomb\paper`
- 构建：`paper\build-paper.ps1`，用服务端 `libraries` 里的 `paper-api-*.jar` 直接 javac，无需 Gradle
- 产物：`dist\CraftBombPaper-1.1.0.jar`

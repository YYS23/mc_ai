##  **MachineGunSkeleton**（Paper 插件，让持弓/弩的生物变成连发“机关枪小白”，并让其他生物刷新时有概率变成小白）。

它注册了指令 `/mgskeleton`，需要权限 `mgskeleton.admin`（默认仅 OP 拥有）：

| 指令 | 作用 |
|---|---|
| `/mgskeleton toggle` | 开启 / 关闭插件总开关，并写入 config.yml |
| `/mgskeleton reload` | 重载 config.yml 并重启射击任务 |
| `/mgskeleton status` | 查看开关状态、射速、箭伤、箭速、射程、刷新转化概率 |

无参数或其他参数会显示用法提示；支持 Tab 补全 `toggle`、`reload`、`status`；没有别名。
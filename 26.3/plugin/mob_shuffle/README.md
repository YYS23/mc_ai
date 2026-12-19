## 每隔一段时间把已加载的生物随机替换成其他生物
指令	作用
/mobshuffle 或 /ms status	查看当前状态、间隔秒数和距下次刷新的倒计时
/ms start	启动（继续）定时刷新（仅当前运行状态，不写入 config.yml）
/ms stop	暂停定时刷新（仅当前运行状态，不写入 config.yml）
/ms now	立即执行一次全体随机替换，并重置倒计时
/ms time <秒>	设置刷新间隔（≥1 秒），重置倒计时并写入 config.yml
/ms reload	重载 config.yml 并重建生物池
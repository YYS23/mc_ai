`mobsmall`，通过原版的 `scale` 属性缩小所有非玩家生物的体型
指令	作用
/small 或 /small info	查看状态（默认倍率、单独倍率、跳过类型、已加载 / 已处理生物数等）
/small scale <倍率>	设置默认体型倍率，范围 0.0625 ~ 16，写入 config.yml 并立即重新处理
/small type <生物>	查看某个生物单独设置的倍率（如 ender_dragon）
/small type <生物> <倍率>	给某个生物单独设倍率，范围 0.0625 ~ 16，写入 config.yml
/small type <生物> reset	取消该生物的单独倍率（remove 同义）
/small reload	重载 config.yml、重启定时补齐并重新扫描全部生物
/small rescan	立即重新扫描并处理一遍已加载的生物

末影龙无法缩小，有bug

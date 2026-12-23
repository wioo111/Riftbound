# #59 寒潮与血月主事件竞合：真实原生对照
旧自然 A 复用真雪点但未抽中寒潮（NO_SAMPLE）；旧自然 B 在原夹具范围未得到合格雪地预检（HOLD）。两臂均正常保存退出，不作为功能通过。
新对照 A/B 使用同一份 seed−50119 天然冷盘（42独立哈希、原生天气已降雪、无旧本地主事件），相同玩家与站立点(5430,104,3655)、生产算法认可同一庇护位置(5439,104,3655)，没有改地形。A/B私有输入钩子只在完成真正抽签之后给一次固定返回0，记录A原抽15、B原抽8；不写槽、不直接发提示。原生游戏在第10日推进，双方同在服务器tick1800实际分配寒潮，warn/start 均真实，slot同owner/site/Due1900/Expires2600；tick2060真正血月OMEN+单次blood.warn，A仍留寒潮slot到2080。B在2060清空Owner/site/Due/Expires/worldEventDayTime，Next50060恰原生冷却+48000，2080仍保持；实际没有过时cold.end覆盖血月。没有观察到 A 的后续提示覆盖，证据只证明活动槽重叠。两臂正常四维保存、EOF、exit0，原母盘未变。A正常下线后服务器还会通过原逻辑清旧slot，须区分在场t2080和最终存盘。B冷存盘读回Next50060。
生产补丁是 sources/WorldEvents-R2-on-V2-7504.patch.gz（无损解压），无私有钩子；含 production private候选59f666的唯一 WorldEvents.class 调度修复，保留V2 observeClock。controlled源码仅复现用途，禁止两只私有候选JAR进入发布。本次只证 transition，fresh acquisition为另一独立对照。

二进制来源说明：build-only-unused-observer-receipt.json 的 892fa… 是合成非受控生产B时编出的备用探针，未用于任何实际试验。实际自然抽样每臂 input/terminal 固定 c348f68f…f92cd；两受控实测每臂 input/terminal 固定 0ece3b6b…35d3。所有实际日志的哈希和探针绑定以 independent-check.json 为准。

观察器来源澄清：production-candidate-receipt.json 中 892fa… 指短编未安装、未执行的备用观察器。实际普通自然两臂input/terminal的观察器是 c348f68fc881e314be5b6f1a6ee66bf2ada630f03e82a3834d33c849ba0f92cd；实际受控两臂均为 0ece3b6bd4bc008e67ea49e4ae9b5393686809ce97803df84aab808c632e35d3。原始日志与回执不改写。实际纯生产修复从独立补丁 b93b59607449ac41082c5e47a7815751d305829725dea32db8ad0d521df3b189 合入本地 ebaec949，未包含任何私有随机输入钩子。补丁与测试源只归档于 docs，生产构建不包含它们。

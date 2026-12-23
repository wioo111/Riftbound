# #289 逐项验收（正式0.19.1）

正式包 a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4。历史机制：0.19.0→0.19.1 战旗、唱片注册、标签、模型/图案/声源有关的70个筛选归档成员70/70逐字相同。以下编号严格来源于原Issue。

| ID | 注册 | 实际验收 | 尚待 |
|---|---|---|---|
| I20 | pattern_crown | C2/C4原版织机；C9史莱姆两贡献双方各1、关闭掉落拒绝、重复死亡拒绝 | 10%再次、冷读和图形 |
| I21 | pattern_gaze | C2/C4原版织机、模板保留 | 真实首次最终死亡/再次10%、冷读与图形 |
| I22 | pattern_winter_horn | C2/C4原版织机；C9独眼巨鹿真实原始死亡、未贡献者不发、复活后不发 | 10%再次（独立原始个体）、冷读与图形 |
| I23 | pattern_ring_serpent | C2/C4原版织机 | 实际各节伤害贡献与最终根死亡、再次10%、冷读与图形 |
| I24 | pattern_veins | C2/C4原版织机 | 实际护卫清除→首领最终死亡、再次10%、冷读与图形 |
| I25 | pattern_gear | C2/C4原版织机 | 实际共享伤害/最终死亡、再次10%、冷读与图形 |
| I26 | pattern_deep_tide | C2/C4原版织机 | 成年本体最终死亡、再次10%、冷读与图形 |
| I27 | pattern_moonwheel | C2/C4原版织机 | 实际三眼→核心最终死亡、再次10%、冷读与图形 |
| I39 | record_snowline | 0.19.1真实天然木桶中奖获1；冷重启不重抽且玩家仍持1；原版播放/比较器3/回收C4 | 真实完整播放、客户端卸载音频停止 |
| I40 | record_last_bell | 0.19.0 seed2029 (761,140,237) 真实原生容器生存取得；原版播放/比较器5/回收C4 | 真实完整播放、客户端卸载音频停止 |
| I41 | record_purple_earth | 0.19.0 seed2029 (1308,40,-1873) 真实原生容器生存取得；原版播放/比较器7/回收C4；1381真实tick自然停止 | 客户端卸载音频停止 |
| I42 | record_sunken_ship | 0.19.0 seed−50119 (886,43,-1830) 真实原生容器生存取得；原版播放/比较器9/回收C4 | 真实完整播放、客户端卸载音频停止 |
| I43 | record_stars_fall | 0.19.0 seed2066779 Far Rift(-4644,82,4388)真实原生容器生存取得；原版播放/比较器11/回收C4 | 真实完整播放、客户端卸载音频停止 |

C2/C4：图案匹配、点击、保存标记、扣旗扣染料保留模板，原版花纹可用、原版旗帜复制/盾牌转印。C4真实原版唱片机5首正确插入、声音注册、比较器/时长、漏斗接受/满拒、实际弹回同一份。完整播放早期失败保留，后续真实临时票恢复 C4-record-full-duration 1381 tick通过。未把模拟ticker当实际时长。八旗叠层上限仍单独补验。不得凭共用路径宣告八旗全部实机。

## I39 真实正例证据
历史3个天然容器15%未中奖、实际LootTable固定256次36命中，受控seed29机制正例不算天然。
0.19.1 新筛查83,205格/543冷候选/74原生中奖预测/0结构；再扩展：seed120793123 17282..66048（48,767格）、seed12001 66,049、seed735 30,049格，原生候选1。筛选非全世界概率估计。
- 原生有效 seed735 Start(-7838,1357), bbox[-125403,134,21714,-125393,139,21719]，原版木桶(-125395,135,21716)。真实保存FULL区块、原模板micro_ice_temple_1、未开LootTableSeed8155967325075832841完全匹配预测。该坐标距原点水平约127km，是极端距离筛选结果，不代表普通玩家易达；未修改生成门槛和掉率。
- 初次脚本错将木桶写成箱子，保留失败记录，容器未开启。复制真实原始保存世界；25个FULL已加载，生存角色原版右击CONSUME、ChestMenu slot20、shift-click transfer=true。桶剩7件普通物品，无LootTable。
- 只读实际玩家存档UUID aa3362c3-eb8c-4694-adcd-04276c5f0a6a，playerGameType=0，Inventory Slot8 record_snowline Count1。冷重启后该玩家仍持1，桶无LootTable、唱片无重复，原生扫描 candidates=0/finds=0，四维正常保存退出0。
- 辅助定位/区块加载+真实生存服务端操作，非无辅助寻路/真人听感/GUI。未修改正式JAR、未代写物品或掉落种子。

证据（close-crafts目录下私有输出，供总控独立归档）：
| 路径 | SHA256 |
|---|---|
| brush/run-ice-archaeology-records--50119/warm.log | 3f22225f5f58602bf09c2d51b8f48d5b3806085641fe3c359d92117a7573e348 |
| brush/run-ice-archaeology-records--50119/receipt.json | 924176a3f7abd40510130819778641339dd5f2d1dfa069fa34e5ebf94eb8d02a |
| brush/run-natural-winning-ice-735/warm.log | d92270e5741162d497b0a0420e11631c8293aae72d7db693be66cd9d89b3f65c |
| records/native-735-preopen.txt | c2af7c4b06ca3128164c9ec5c230ef5671da6c2d01362e668c0e7d44fe95427f |
| brush/run-natural-winning-ice-v2-735/warm.log | 445c6f5a31839e1b79b1215087a4cb5a9ed2fd6a71881af6435984325a967416 |
| brush/run-natural-winning-ice-v2-735/cold.log | d8e0603b66569bced8d99140badef1c349bd0211c3cb20dfbd39d5470f031d71 |
| brush/run-natural-winning-ice-v2-735/receipt.json | 7c1a9d0c2a04a014fbe4d2a4360342014102439d0f5baae741a1f9d3bd517b0d |
| records/snowline-player-save.txt | cd3ef704135b404009016259f8740c7f5ab0124ddf9cdbd9854ee6cbe674f152 |
| records/NEVER-SHIP-RecordClosure-v3.jar | d6ddc8b1c3f28482394e2db06dd8dab98b4427a59a11bfb52d7be024db5f0d50 |

源码：records/src/privateqa/discs/DiscProbe.java，records/control_loot_seed.py，records/read_native_735.py，records/read_saved_snowline.py，brush/run_ice_records.py，brush/run_natural_winning_ice*.py。私有测试观测器不进正式包。

五首音源由tools/crafts_9.py独立合成，不含外部歌曲样本，不同调式、和弦、motif、节奏、音色。ffprobe实际72/70/68/76/80秒，等于注册1440/1400/1360/1520/1600 tick；双语名、字幕和原版records标签均存在。真人听感及卸载声音仍需实际核实。

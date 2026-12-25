# dc1 冷闭世界独立逐构件审读（真实原生物理，视觉不代签）

输入固定为 source `dc1fc78d32bba87d36fcfaa9d1c6895abc05c5ebb7a9a32fe60aef92c9ae16eb`、原始grid `9df1b75c760c0230e0cf49adecbafa8ca65c0795e1e2aad3e23c9c4be8e4a568`、实际JAR `cac704f0c2c01b0beb47a12b38c0152a7eda99888ec416469c8e17cc29f14a86`，seed7105814753089342048、原生根[-558,436]、本地原点[-9040,36,6864]、NONE旋转、128个实际已保存pieces，197 FULL。仅读取F独立实际自然生成且正常停止的 donor world，不读仍活动的冷复验副本，不修改任何存档。

- 前置原生收据 SHA e1e94c521ba83ef5d598f10095163e93b9d06676743715f60f026e53cd06af14：229110/229110来源见证、Java0/EOF、四维度force=[]。
- 原闭合Anvil报告 SHA93efc79137438e513d9c26f0a6621d10702af232d413933472396e36cb8bc807：197 FULL、128 pieces、229110/229110，零问题。其原明列状态属性仅通过原生形状/名字检查部分覆盖。
- 这次独立直接解码保存的Anvil block palette：**712/712 显式mechanisms名称与全部明列状态属性**，原24组3608正反路线中心及独立入口78中心，合计3686观测中心、7317不同支撑/脚/头原始状态全吻合；26箱实际ID/未拆封原LootTable/盖AIR全吻合；原533到dc1的101格功能变更全部实际保存精确；六个冶炼炉真实南向lit、对应两脚头AIR的工作面和原两段magma均保留。前后整donor文件SHA清单一致。物理回读不等于实际玩家直行/红石时序/战斗/照明。
- 压缩明细 [actual-cold-art-rows.json.gz](actual-cold-art-rows.json.gz)，SHA e749281781e11950b23b5aeb62914172a2a3264e09b7a52f3c3a7f95353e387c；[actual-cold-art-summary.json](actual-cold-art-summary.json) SHA dd4cc86d7c669654268bfa5b1424961bf0edfd8b6871916bbc7546ee005475e2。各条含本地XYZ、转换后原世界坐标、实际完整原生状态及预期来源。使用 `tools/review_badlands_dc1_cold_art.py` 对实际闭合世界只读复算。
- 严格边界：**dc1不包含后续5e3ff4df和18bae636** 的额外路标、秤台、报案窗、走私暗格和后续照明调整，不能借此签后续源或JAR。

## 30项现场物理覆盖和视觉状态

下列物理代表在真实dc1冷存档中读取了相关路线、原状态或构件；所有视觉和实际玩家动作必须以随后单独客户端镜头/输入证明，当前没有原生图像时均留待验。并非以路径数量替代审美。

|编号|实际物理证据|尚不能据此签收|
|---|---|---|
|01|sourceEntry/approach实际源路线支撑和脚头一致|首次自然视距发现|
|02|290普通轨、64动力轨全明列属性一致；原断轨源|实际乘车及断口可辨|
|03|cart/cart2两段、两个补给真chest/盖AIR|自然发现马车；新方向牌后续未覆盖|
|04|approach源门口与路面实际一致|原版门入场可见性|
|05|approach/front实际掩体间行走源证|实战射角与双方绕行|
|06|watch路/梯实际形态及顶箱|真攀梯/高台险情|
|07|approach/front/west/kitchen等路与街面保存|实际街道远中近图|
|08|kitchen及inn实际通路|背巷真实首玩判断|
|09|upper/down/kitchen路、原窗影条件与实际箱|酒馆室内外真实客户端和预警|
|10|inn原路线；新真实接待台原101改格中实际保存|住店两侧可读和操作|
|11|front/west/upper路、原官署档案与箱|后续新报案窗未覆盖、室内真实图|
|12|down实际牢区支撑、路径、原铁栅源、箱|人物战斗和暗口|
|13|forge路径及原箱|炉/砧真实操作|
|14|原生产体素见证、forge连接路径与箱|真实射击试位|
|15|grocer路径、箱|新秤和照明未覆盖|
|16|vault路、双侧实际stone_pressure_plate与east铁门、两箱|真原版踏板开门、返回|
|17|stable路和箱|实际马厩活动|
|18|原梯明确面向和水塔实支撑|真人梯及顶层可读|
|19|101改格中16北梯、三开口与实护栏实际保存|新机房真攀返回|
|20|chapel原路线、梯、bell状态|祭礼室实景和钟互动|
|21|graveyard路径、墓地箱、新2级双宽实阶|真下墓/回步|
|22|真实native junction north_west、floor lever未激活、三北轨、两止挡、主轨east_west不变，孤轨原位AIR|原版拉杆切轨及矿车停靠|
|23|freight路径、源梯与箱|实际仓面和吊运|
|24|原工业源体素见证和pit/freight路|实际货运环境|
|25|六炉lit、南向、对应安全站、原两行magma真实保存|真操作与实际热源效果|
|26|pit/trestle/ladder原高差与多层路线|实际高差升降与战斗|
|27|seam/rail/deep实际路及原轨形状|实际矿道声、绕岔、运货|
|28|down/seam真实路径、原源遮挡和箱|后续新增暗格未覆盖|
|29|两真hook attached、8wire属性、真bell及alarm区域源|真实触发、剪线、单次报警/音效|
|30|deep/return路线、深箱未开原表、真拉杆与两半门|真实取物、抬灯、开闸与撤回|

生成证据时独立确认银行x87..95,z86全部支撑y36 stone_bricks；x90和92有实际y37踏板，两上格AIR；x91真实y37/38相同朝向铁门（初闭），其余x87..89、93..95 y37..39 AIR。这为后续原版W步行的安全布场提供纵向证据；不要预开门或声称源模型已经操作成功。

## 实际独立冷复开后二次读回

独立实际冷重开原生收据 eeca0161006719d541c59b939ec7385103d765a7153b4f24c5a069aa92599036（229110/229110，Java0/EOF、4 force空、原donor未变）；正常关闭后独立闭Anvil收据 1c1b21359184b6ee3def9f6277c1ef40b9e5f55b9f71a37e4fb49644a47349e6，197 FULL、128 parts、0问题。对该已关闭冷副本再运行本独立工具 `--mode cold`。完整712机制+7317路径+101改格+26箱+6炉的实际原生属性明细，压缩结果**字节完全一致**于首次物理读取 e749281781e11950b23b5aeb62914172a2a3264e09b7a52f3c3a7f95353e387c（以文件SHA/summary为准，逐条无需重新推测）。本次在冷副本全文件前后SHA确认一致。二次 [summary](reopened/actual-cold-art-summary.json)，SHA 99441025d87beae2367d0ff6e5d56e19ff5b898d99909249ee63c658a048a71b；[原生逐格明细](reopened/actual-cold-art-rows.json.gz)。两次测量不代替实际客户端与功能操作。

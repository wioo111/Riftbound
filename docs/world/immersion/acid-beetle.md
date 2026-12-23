# #324 腐囊巨虫 / Acid Beetle — 独立六维增量
## 根集成清单
- `WildCreatures.type` 的 cue switch 单独加 `case "acid_beetle" -> new String[]{"hurt","death","alert","action","slither","vent"};`；sounds.json 两项 `wild.acid_beetle.slither`、`wild.acid_beetle.vent`，各自一个同名 `riftstrata:wild/acid_beetle/<cue>`，subtitle `subtitles.riftstrata.wild.acid_beetle.<cue>`，attenuation_distance 16 与其他原生音源一致。双语字幕：沉湿蠕动 / Wet writhing；腐囊泄压 / Sacs vent. 两段原创新音源由本脚本确定性合成波形、24kHz mono Vorbis，不用外部素材。旧四 cue 保留。
- `tools/wildlife_assets.py:generate` 对 acid_beetle 调用 `from immersion import acid_beetle; acid_beetle.model()`，替代旧 beast 分支和后续旧 rig.save（可和其他独立生成器共享统一入口）。可选音频生成时调用 `acid_beetle.audio()`；不得覆盖专属文件。已生成 23骨39立方体 PNG UV / 7个原时间轴 clip / 2个原创 OGG。
- `WildCreatureRenderers.Model.getTextureResource` 对 `mob instanceof AcidBeetle` 且 `(mob.getUUID().getLeastSignificantBits()&1L)!=0` 返回 `riftstrata:textures/entity/acid_beetle_ochre.png`。个体变体保持同一 alpha/碰撞/眼高/寻路，不随机缩放狭道生物。
- 专属 AcidBeetle.java 直接纳入；其他生态关系由#319/#320双方判据完成，巨虫一侧不主动召怪、不复制、不改变原自然生成。宿主必须真实活体/同loaded level/实际邻近，离场或卸载由响应侧复核失效；无宿主则不触发。
## 实际设计和原规则
五段重叠软腹（前后伸缩波相差4tick），十密短足，头缩进前端肉褶，四大小不同的液囊不对称，步行可见逐节推进，仅它连续伸缩躯干；不共享裂岩潜虫的钻动或血囊爬虫的爬行剪影。静息低幅呼吸，受扰头转，受击弹回，死亡逐节塌软并在原14tick酸爆时泄囊。原20t attack 动画16tick吐酸，死亡19tick保持，其他原长度完全一致。现有原生碰撞.96×.67m、健康15/攻击属性2基本值与自然来源、奖励、不取消死亡和NBT防重发全部保留。目标腐地导航速度.88倍（仅原追击路径；正常巡游原.72），直接寻路失败且结束才每40tick尝试最多2个安全加载侧步路径（≤8节点），无挤墙、无传送、无强载。原射线碰撞、原1.7/3直接酸、原2.05/2死爆、16t警告/predicted+lead、52冷却及离场 stop 均不改。真实移动22连续ticks且原地面支承才沉湿声；腐化真地面短命孢尘和落皮色颗粒，未加入持久污染、实物蜕壳或额外掉落。原警示外增加近体短孢子与泄压声，不增加伤害区。
## 验收边界
`PYTHONDONTWRITEBYTECODE=1 python tools/immersion/check_acid_beetle.py` 实际通过。逐半tick采样全部7 clip，五相位0.25/0.45/0.65/0.85/0.05s，最坏相邻实际主肉体重叠0.599px；最高10.593px、最大宽12.250px、长度15.042px、最低0.032px（固定物理15.36×10.72px，模型局部尺寸只证明未摆动坐标的视觉长度，转身/实体真实碰撞待测）。原图 alpha 一致、UV/骨簇连通/所有原动画时长静态检查、两OGG实际解码。待根真实统一编译和生存实机：腐化自然实体；窄路堵塞→原路径绕行；16tick预告→真实吐酸正常与掩体负例；接受死亡14tick爆/取消→无爆/重登不重复；真实#319栖息和#320觅食、宿主缺失及卸载和群聚预算；客户端低粒子和静音字幕、多视图动画、TPS。不可宣称本静态通过就是上述原生通过。短时蜕皮颗粒只是一种局部环境叙事反馈，不新增实物蜕壳玩法。

# #299 水鬼 · 万物有灵专项

基线 d233f77553bdba5735ea1878f0999c1277f35701d88d825c035d281423f95732。
注册 riftstrata:drowner、宽高、原伤害、原生成规则和原攻击/反制测试不改变。新增行为局限水域与刚出水的短时表面反馈，不新增物品、方块、状态条或生态调度器。

## 已实施独立资源

- 在已获确认的低伏、宽肋、前伸手掌模型上保留原立体方块、骨骼及其UV；补五组分段湿发、小面积浑眼、指间残蹼、单肩泥贝水草、缠踝断绳和残衣。新24骨骼/63立体方块独立 UV，皮肤基于青灰湿冷色。原先清晰的低位、横向外伸手掌剪影保持；不同于尖啸亡灵直立、高位开口。三份纹理变化集中于水草、绳与衣物，UUID 稳定分配；碰撞与视点不变。
- 陆地手先拖、双腿交错、头部观察短停；水中浮发、重心倾斜、缓游和潜静。水面静窥姿势每53个采样实际变换：水线18.5模型单位，非头与附发最高17.655，双眼高于水线；客户端依实际水深补根骨位置，头与眼露出，身体和双手仍水下。水深过高时转潜静。移动、静息循环独立，所有旧18/18/13/9/19刻战斗/受击/死亡原关键轨道保持，附属物增加惯性。原动作优先级不变。
- 九种原创程序合成单声道 Vorbis 24kHz 音源：逆流、潜游、上岸拖行、入水、出水、警觉、抓取、受击、死亡。确定性噪声、滤波、振荡及气泡包络来自 tools/immersion_drowner/generate.py，无外部音源/采样。音源依据仓库许可证授权。五个新ID及现有四字幕由 Integration 按键增量注册，12格衰减，普通水声限频并避让现有战斗音轨。
- 真实水中当地位置逆流粒子，在离水后实际脚移动且有固体承托时持续最多100刻的细小水迹；不设置方块、不永久留痕。低粒子时真实区域音和字幕仍可读。自然水中缓游目标只从已加载、实际有水且实体碰撞可通过的三格内选；既有 Hunt 和 Float 优先。原浅水拉拽判定、盾牌、2.8格退避、18/42刻攻击恢复不改变。
- 真水中的小鱼在实际水鬼移动接近、3.5格内、视线无遮挡时，用原版导航在水中短距离开。每40刻一次，最多3条本地路径，30刻内结束；离水/鱼消失/离开后仅取消仍由本次水鬼取得的旧路径，不覆盖后来的原版导航。没有跨物种生成、伤害、附加掉落或持久记忆。

## 复现与证据

在根目录执行 python tools/immersion_drowner/generate.py。--audio 使用 FFmpeg/libvorbis 输出原始程序音源（默认保留提交音频）。python tools/immersion_drowner/verify.py 运行资源确定性、UV边界无交叠、历史战斗轨道逐值一致、各循环首尾、模型水线、三纹理、音频单声道解析与实际三维立体关键帧投影。static-receipt.json 保存真执行结果；offline-model-keyframes.png 是真实生成几何的离线投影，offline-silhouettes.png 上排水鬼、下排基线尖啸亡灵相同尺度遮名对照。离线投影不等同 Minecraft 渲染；UV像素材质保存在 PNG。

## Integration 单一写入接线契约

1. LongNightBeast.Drowner 唯一维护者添加 private final DrownerImmersion immersion=new DrownerImmersion();，registerGoals() 在 super 之后加优先级5 DrownerImmersion.swimIdleGoal(this)；customServerAiStep() 先 super，再 immersion.tick(this)；movementAnimation(boolean moving) 转给 DrownerImmersion.movement(this,moving)。不要改变原 Release。
2. LongNightCreatures 只为 drowner 注册 reverse,swim,shore,enter,leave。现有四声音 ID 不变。合并 tools/immersion_drowner/{sounds,en_us,zh_cn}.json（旧四字幕按新文本替换；其他物种不变）。
3. 共享主生成器完成原八种 rig_for 后调用独立模块 generate() 与 fragments()，再汇总声/语言片段；不要在 rig_for(drowner) 内调用独立生成器，避免递归。私有模块用临时路径重建原批准 rig，再增强资源。
4. 仅客户端模型 getTextureResource 对 Drowner 依据 DrownerImmersion.variant(d) 选择 drowner_variant_1.png / drowner_variant_2.png；0保持原名。setCustomAnimations 在 super 后且实际静窥、非死亡、非触发攻击时，将 root position Y 加 DrownerImmersion.peekOffset(d)，使用实际局部水深，所有移动循环已有明确零根骨轨道复位。客户端状态不参与伤害、碰撞或寻路。

## 真实验收待接续

- 同一真实自然水岸区，普通装备接近；先观察逆流声/小水纹，再靠近见双眼，实际移动后湿迹；站立浅水、举盾、拉开2.8格、遮挡、移出水及全程恢复窗口，记录真实伤害和无连控。既有在旧版真 Forge 的安全反制与原版 NATURAL 受控选择唯一UUID证据不替代本次新资源回归。
- 捕捉原生鱼和水鬼同场、鱼缺席、水鬼静止、离水、卸载、冷重载。真实导航路径和鱼的实际位置记录，明确无新鱼/实体生成。检查重复触发间隔、原路径结束和水鬼死后无新效果。
- 当前候选在实际 Forge 客户端录前侧背、实际水面深度、浮发、登陆/离水、攻击/受击/死亡、低粒子/静音字幕、三个UUID换皮及冷存档相同纹理，比较尖啸亡灵实际剪影，保留已批准原模型轮廓和视点。独立服务端类隔离、35物种集成性能由 QA 在唯一JVM槽统一执行。以上未运行不标通过。

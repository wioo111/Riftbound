# #300 尖啸亡灵 · 万物有灵
基于 ca21c9abdc46。沿用原实体 ID、地下真实自然栖息地、生命17、速度0.23、攻击3、碰撞0.68×1.93、原生近身伤害和召援上限/反制。22骨46盒体独立建模、UV和3稳定UUID变体；不改变真实体型。消瘦垂直柱身高肩、并腿、破袍，双臂高折、手指捂耳，极大空腔为真实三维口壁与深黑内腔，下颚独立至胸。纵向喉管伸展，不使用胸前三条横纹。实际原始水鬼则横向低伏宽体、前肢在下、无高举捂耳；同尺度遮名剪影、正侧背、实际关键帧和原始尺寸比较见图片。

## 动作和生态
30t原蓄力时间内胸x/z分别扩至1.38/1.48，胸y 1.07、喉管1.24，最后头后仰36度，jaw开28度；18t原释放第0帧严格续接末帧，头进一步后仰45度、腔体伸缩，尘屑方向对应实际传播。实际伤害仍只由原有 release/hitNear，13t攻击9t受击19t死亡保持原持续时间，原受击时胸回落。遮挡/受击取消蓄力后立即取消对应listen，不再发后续短吸气脉冲；末次在途音不足3t，无客户端无限音循环；动作中断过渡回静止。
- 原生附近已有Monster、无目标、可看见受害者、10格内且属于旧普通敌人分类（包含棺甲亡灵，排除其他尖啸、凋灵、远古守卫及其他Boss）。新增同一源到盟友实际原版碰撞体素路径、原羊毛六射线衰减，所有经过区块先确证已加载；原有最多3只，不召新实体。只真实 setTarget 成功才画传播尘，200t同UUID去重，绝不递归尖啸。临时记录源实例清理，不存档全局态。
- 实际目标和每位成功接收盟友各方向，每1.1格一粒原版POOF，总至多36左右，必须射线畅通，未召援也只有真实目标方向反馈。没有假敌人、没有方块改变。
- 原5声音 ID 中4个保留并加 inhale，共5份原创本地合成Vorbis单声道24kHz。尖啸0.86秒三个峰段，不重复排队。发声以真实实体眼部为位置，10格内服务端按玩家真实体素遮挡发一次实体位置信息；墙/羊毛挡住时仅4格内低音量14%残声，更远不发送；实际召援完全阻断，原近身攻击不改。静音仍有真实胸扩/尘传播。0.14s吸气片段每8t，取消后停止后续发送。

## 统一 Integration 接线（本分支不修改共享文件）
1. LongNightBeast.Shrieker 专有 final ShriekerImmersion immersion=new ShriekerImmersion()，原注册/目标/属性/受击interrupt(50)保持。announce override 调 super.announce(target) 再 immersion.begin(this)，duringWindup override immersion.during(this)，customServerAiStep super 后 immersion.tick(this)。override void cue(String cue,float volume) 若 alert 就 ShriekerImmersion.audio(this,cue,volume)，若 action 则不走原全局声；其他 super.cue。真正 release 保留原 if (!(level() instanceof ServerLevel server)||!visible(victim,9))return；以 immersion.recruit(this,victim) **替换原循环**，之后原 hitNear(victim,2.3) 不动。recruit 才播放有效 action 音和真实方向尘，避免重复；不能再走原循环。ordinary 方法可删（已隔离移入 helper）。
2. LongNightCreatures shriek_wraith cue列表 hurt,death,alert,action,inhale；原声ID保留，renderer texture 按 ShriekerImmersion.variant(mob) 分派 shriek_wraith_variant_N.png。
3. 原 shared long_night_creatures 生成结束后，调用本独立模块的 generate()+fragments()（with_audio时 audio()）；按键合并专属 sounds.json/en_us.json/zh_cn.json，10格 attenuation。禁止覆盖其它物种或重新引入旧胸三横条。

## 实际验证与剩余
PYTHONDONTWRITEBYTECODE=1 python tools/immersion_shrieker/verify.py：原时长逐项、蓄末和释放首胸/头/身/颚/喉/双臂相同、UV无重叠且位级重生、三变体真实、同尺度水鬼体型比较、站立/蓄/释/死亡接地实际模型采样和声音实际codec/hashes通过。图片为离线几何投影，不是Minecraft客户端；未运行JVM。
最终正式同一JAR复验：钟乳/繁茂/深暗原生自然；无援军、真实棺甲和其它原版普通同场、第四不被调用、已战斗/无AI/其它尖啸/墙/羊毛和空白/同伴缺失，重复攻击同UUID去重及冷重登清理。真实近身伤害与中断控制沿用旧验收并实测新表现；同一水鬼实际客户端正侧背剪影、静音低粒子、吸气扩胸、后仰腔体、尾音最大不足3t、真实遮挡声量和字幕、碰撞/帧时/TPS。静态收据不替代上述实测。

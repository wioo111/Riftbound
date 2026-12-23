# #301 红衣幽魂 · 万物有灵

独立工作树以 843c8340 为基线。保留原 0.68×1.81 碰撞、17 HP/4伤害、原遗迹实体、掉落和显形反制。仅真正 NATURAL 的实体记录 RiftNightApparition，旧遗迹/NBT 保持既有战斗。纯视觉 UUID 稳定三种褪色程度，体型不变；专属连裙全角度没有腿足几何。

## 实现
- 独立三维旧嫁衣、双层破盖头、六束腰际黑发、水袖和白指、拖绸、连续裙底。静息与滑行 root/body 均零位移零倾斜；裙袖拖绸附骨依次落后。听、原攻击、显形、受击、19刻死亡保留既有时长。
- 稀有权重1：仅七个原版森林/针叶林群系，主世界 14000–21999、原版敌对出生规则、露天边缘且附近有真实枝叶。拒绝 CHUNK_GENERATION，真实 NATURAL 由原版玩家距离/怪物上限控制。遗迹及既有命令不受限制。
- 距有效玩家8–36格且无人注视时，原版寻路选侧移5+远离2，拒绝不可达、超过18节点、未加载和过近路线；连续注视马上停止路径和水平惯性。120–199刻冷却。自然个体只在玩家主动面对进入5格才沿原战斗机制，绝不靠传送贴脸。昼间、新近、无有效玩家、障碍停止换位。
- 真实枝叶下只在有效近玩家、非战斗时同步一个薄片位置，并低频五粒红色尘；客户端渲染褪色实形布片，无方块/实体写入。枝叶/空间消失、离开、进入战斗和死亡立即取消，卸载不持久保存。实际移动才触发绸声，移位开始有微响。
- 声音事件钩子只响应羊/牛/猪/鸡原版 ambient（不是受伤、脚步、危险、夜晚拟声），7格内实际活着非战斗且临时安静窗的幽魂取消一次声音事件。60刻窗口，200刻冷却，离场清零，不改动物持久数据/静音标志；旁观同一幽魂不影响世界其它声音。
- 6份原创本地合成声音，24kHz mono Vorbis，来源 tools/immersion_red_ghost/generate.py 的种子滤波噪音和短音包络，无第三方素材，12格衰减。原有4声音 ID 保留，另2 cues。

## Integration 必要接线（本分支不改共享文件）
1. WildCreatures.type 的 red_clad_ghost 专属 cues 使用 hurt,death,alert,action,cloth,appear，原有 Bell 不改变。在 placement 注册 RED_CLAD_GHOST，ON_GROUND / MOTION_BLOCKING_NO_LEAVES，RedCladGhost::canAppear，Operation.REPLACE。
2. WildCreatureRenderers.Model.getTextureResource: RedCladGhost g 且 g.textureVariant()>0 返回 textures/entity/red_clad_ghost_variant_N.png。Renderer.render(T mob,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) 在 super.render 前后、实体本地坐标时调用 RedGhostTrace.render(g,pose,buffers,partial)。shouldRender 若普通拒绝而 g.clothTrace 存在，检查正常距离并 frustum.isVisible 对实际枝叶下方 AABB；不关闭其它实体剔除。
3. 共享生成器完成原有 wildlife_assets.generate() 后 import tools/immersion_red_ghost/generate.py（与其它 overlay 路径隔离），调用 generate() 与 fragments()；合并本目录 sounds.json/en_us.json/zh_cn.json 按键覆盖本物种六声，不覆盖其它；with_audio 时调用 audio()。独立 biome_modifier 同时纳入最终生成链，不应被清理。
4. RedGhostQuiet 是现有 Forge 自动事件订阅器，禁止重复注册。RedGhostTrace 为客户端专属且只由 renderer 引用。

## 已执行/待实测
PYTHONDONTWRITEBYTECODE=1 python tools/immersion_red_ghost/verify.py：独立生成重现、UV 边界与不重叠、八 clips 骨骼和循环闭合、无腿足、root/body 滑行直立、三纹理、六音频有效。多视角/关键帧与等尺剪影使用实际三维盒体离线投影，第二剪影行是实际夜婆。静态收据含真实 SHA，不声称游戏实际显示。

独立生存运行待统一编译及真实客户端：A 原始已生成庭院居民保持显形和伤害；B 真 NATURAL 森林边缘长夜，玩家16–32格，注视记录坐标不移，反向180°原生路径在不逼近前提下真实位移，复看立停；C 墙/窄路和近玩家负例，无传送穿墙；D 枝叶真出现和清理，低粒子仍可见，折枝后空；E 同场羊/牛实际 ambient 事件短暂取消，受伤/危险照常，离场恢复，无重载永久静音；F 保存旧/新幽魂同UUID状态、实际声音/字幕、正侧背、受击死亡、性能。必须以最终单JAR真实日志/截图确认，不得以静态代替。

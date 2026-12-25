# 恶地聚落 · 方块模型与接入基线

这里保留完整制作成果，供本地 Super 接入 Riftstrata。正式接入与验收按 [SUPER.zh-CN.md](SUPER.zh-CN.md) 执行。主线接入前的对照提交为 `ed0a90fb55174b952d3e3550d2359db4a67197444ecb63cae876a3f713c716a7`。如本地已有后续开发，以实际代码和可复现结果核对差异，保留已有改动。

**此目录在模组运行时资源树之外。** 它包含完整的离线体素场景、隔离诊断用数据包与资源包、声画素材、测试与历史对照。这里的检查只覆盖模型和开发数据。没有据此认定自然生成、Forge 指令执行、寻路、怪物 AI、真实听感、战斗平衡或真人首玩通过。

![全镇](views/town.jpg)

[前后同机位对照](views/comparison.jpg) · [酒馆动态片段](views/window.gif) · [教堂](views/nave.jpg) · [牢房](views/jail.jpg) · [地下大厅](views/hall.jpg) · [侧廊和出口](views/return_pair.jpg) · [有声走查 MP4](views/walk.mp4)

录像为 1,909 帧、24 fps、约 79.54 秒。分段镜头间有剪切，模拟了取物时间点、方块变化和听者位置。没有模拟真人输入、完整怪物战斗、游戏光照引擎或实际客户端混音。地图与声源可从源码重建，禁止把这些画面标为 Forge 截图。

## 文件入口

| 用途 | 源文件与产物 |
|---|---|
| 方块制作 | [world.py](world.py) 定义地形、建筑、地上地下连接、战利品和遭遇，末尾执行 [weathering.py](weathering.py)。后者还修改通路、支撑、灯具与宝箱净空，不能漏执行。 |
| 可机读索引 | [integration.json](integration.json) 列出局部 XYZ 下的 127 个部件原点与顺序、24 组路线、26 个箱位、区域、声源、条件方块和刷怪点。[export_index.py](export_index.py) 可重新导出。具体触发条件以 [atmosphere.py](atmosphere.py) 和 [watch.mcfunction](devpack/data/badlands_test/functions/watch.mcfunction) 为准。 |
| 结构和事件 | [export.py](export.py)、[devpack](devpack) 内 127 个 NBT 和 267 个函数。包括分步放置、触发、延迟、重试、取消和 32 处观察点。 |
| 声音 | [soundscape.py](soundscape.py)、[devresources](devresources) 内 8 个单声道 Ogg 和声音索引。listen.wav 是走查用立体声混音，不能代替游戏内独立音源。 |
| 预览 | [bake.py](bake.py)、grid.bin、palette.txt、[ray.cpp](ray.cpp)、localcams、[walk.py](walk.py)、motioncams、timeline.json、spatial.json、两份 changes 文件及 [views](views)。默认视角、对照镜头、剪辑前后的影像均保留。 |
| 离线检查 | check.py、reach.py、support.py、unsupported.py、review.py、sweep.py、validate.py、verify_flow.py、audit_views.py 及原始日志。 |
| 历史 | [before](before) 保留前一轮场景、第一次导出、旧走查、过程脚本与失败记录。Redcut-Study.zip 是早期街口试验。历史脚本和包内旧指令仅用于追溯，不要对当前源运行历史补丁或混装旧包。 |

[SNAPSHOT.sha256](SNAPSHOT.sha256) 固定 961 个原始文件，共 223,332,190 字节。包括历史对照和初版试验。未纳入本机编译的 ray、Python 字节码缓存和三个指向本机绝对路径的临时软链接，均可由源码重建。清单不包含新增的接入文档、索引及其工具。修改正式实现应放在工程的生产目录，保留此对照基线，禁止为消除差异直接刷新散列。

## 坐标与数据

- `world.py`、`check.py` 和原始机位表使用 **X、Z、Y**。数组为 224 × 224 × 112，调色板 ID 是小端 uint16，0 为空气。机位表依次为名称、眼点 XZY、目标 XZY、水平视场角、暮色参数。离线渲染效果不可直接折算为客户端亮度。
- `integration.json`、NBT 和游戏指令使用 **X、Y、Z**。索引为局部坐标，范围 X/Z 0..223、Y 0..111。普通街面支撑块 Y=34，入口脚点 (91.5,35,198.5)。路线点是支撑块，生物点是脚部所在格，区域边界双端包含。坐标变换也要覆盖楼梯、轨道、门、床、梯子、拉杆、绊线、方位、容器和声音。
- 文件名 `cX_Z_Y` 表示每轴 32 格分段的块索引，顶部段高 16。实际放置顺序取 stage/p0 到 p126，不能按文件名字典序拼接。开发包的世界 Y 另加 64。原点、固定高度与入场传送仅用于隔离测试。
- 开发导出只写非空气方块，并带大面积实心地基。直接放进山体会堵住室内、地窖和矿道，贴到自然地形也可能削山填谷。生产实现须区分需挖空的内部、应保留的外部、承重基础与地形过渡，按实例转换。
- 10 个遭遇区、21 个站位、4 个额外触发区、45 次定点声音调用和 14 处条件方块变更。26 个箱位中 9 个引用既有掉落表，17 个为固定样品。开发包使用全局测试状态，仅支持单个隔离样板。自然生成需要按维度与结构实例隔离状态。

## 离线复核

在本目录内运行。基础清单检查只需 Python 3.11+ 标准库。模型检查需要 NumPy、SciPy、FFprobe，媒体重建另需 Bash、支持 OpenMP 的 g++、ImageMagick 的 convert / montage 和带 libvorbis、libx264 的 FFmpeg。Windows 使用支持 Bash 的构建环境，或仅在原生 Python 下做无需 shell 的复核。保留完整 Git 工作树，勿使用会改动原始文件的换行转换。

```sh
python snapshot_check.py
python check.py
python reach.py
python review.py localcams
python sweep.py
python validate.py
python verify_flow.py
python audit_views.py
```

仅在可丢弃的工作副本中执行 `./rebuild`。它会重写预览、导出、声音和日志。用 `python export_index.py > integration.json` 更新该副本的索引。不同工具版本可能改变编码结果，按结构内容、音源和同机位画面对照，不要把原始快照覆盖掉。诊断脚本依赖 Python 断言，不要用 -O。

## 仅供一次性开发世界

这一步允许用命令定位问题，不能计入自然生存验收。新建独立、可丢弃的空白主世界，确认 X/Z 0..223、Y 64..175 全部为空且无其他占用。装入对应的 Riftstrata 开发环境，将 devpack 作为独立世界数据包、devresources 作为客户端资源包，保留各自根目录的 pack.mcmeta。当前包没有自动构建入口。检查命令注册与日志后，按下面顺序在主世界执行。

1. `/function badlands_test:load_area` 临时加载这 196 个区块。等待加载完成后执行一次 `/function badlands_test:build`。
2. 用 `/data get storage badlands_test:test complete` 确认结果为 1b。失败时保留日志并检查最后成功的 stage。不要连续重跑或将其覆盖到使用中的实例。
3. `/function badlands_test:entry` 到达入口。旁观者可以用 `/function badlands_test:inspect/nave` 等观察建筑。观察点函数只定位，不自动还原夜色或事件状态。
4. `/function badlands_test:enable` 启用开发触发器。以生存角色测试预警、绕行、取物和返程。诊断完成执行 `/function badlands_test:disable`，确认放置队列已结束后执行 `/function badlands_test:release_area`。重新测试用新副本，禁用不会回滚建筑、怪物或玩家已造成的变化。

以上命令、强制区块加载、全局测试存储和输入脚本均不得进入正式世界或安装包。

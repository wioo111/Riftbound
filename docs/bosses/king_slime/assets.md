# 史莱姆王：资源

可编辑源文件 `tools/bosses/king_slime.py`。运行 `python tools/generate.py` 或在 `PYTHONPATH=tools` 时运行源文件。Bedrock 几何、GeckoLib 动画、像素贴图及数据均可从独立脚本生成。Blockbench 导入 `king_slime.geo.json`、`king_slime.animation.json`、`king_slime.png`。

两份 GLB 已做本地节点检查：高细节版 11 个 mesh、无动画；方块版 5 个 mesh、无动画，有独立 body、右眼、左眼、嘴与 body2。压缩包只检查本任务白名单源模型和纹理条目。对应来源：[SomeGuyUsingBlender · 107.9k 面](https://sketchfab.com/3d-models/king-slime-36f21229c93a4f23a7ac9a06c7994aaa)、[Agent 1 · 60 面](https://sketchfab.com/3d-models/king-slime-6c0ed679476541579e441a2043c84c3d)，两页标记 CC Attribution；本次只据参考轮廓和部件关系重建、不修改或分发两份原模型，GLB/ZIP/图片原件和导出的网格不入库。正式资源源脚本自绘粗粒度体块，包括有四面体积的蓝胶、内层暗色、独立眼嘴、悬浮乘客、棱角皇冠和宝石；没有复用原图像像素。音乐未引入，动作音效复用 Minecraft 自有的原版史莱姆事件。

骨骼：root 放地面；body 只做表现用挤压/拉长；内部乘客跟随胶体骨骼但有独立滞后；皇冠单独回弹，不随临时挤压变形；固定生命缩放同步实体框和客户端影子。尚需正式客户端记录正背侧/斜上、第一人称、阴影、水下和半透明层排序。

## 0.15.0 出场

凝胶从扁平状态聚起，皇冠滞后弹起再落下。独立片段 `arrival.slime`，30 tick，配套声音 `riftstrata:arrival_slime`（凝胶弹跳和金属轻响）。沿用本档案的既有模型与骨架。新增关键帧和单声道合成音由 [arrivals.py](../../../tools/arrivals.py) 定义，未引入外部录音或新模型。[玩家指南](../../ARRIVALS_0.15.md)。

## 0.15.1 召唤光效

凝胶光滴跃起，三重波纹弹开。保持疾跑可获得跳跃提升 I，持续 8 秒。见[回应召唤](../../SUMMON_EFFECTS.md)。

## 0.15.2 空间出场

凝胶从四周跳向中心，身体从地面聚起并回弹。沿用已有出场骨骼、音效和[回应动作](../../SUMMON_EFFECTS.md)。

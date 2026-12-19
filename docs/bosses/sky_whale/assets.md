# 可编辑资产
`PYTHONPATH=tools python tools/bosses/sky_whale.py` 重建可由 Blockbench 导入的方块几何、12 骨骼、54 独立 UV 盒、贴图/发光层与 8 动画。加 `--audio` 重新合成程序原创叫声，需本机 FFmpeg/libvorbis；采用纯正弦波调频，无外部音频片段。光由 GeckoLib 模型发光层实现，不刷光源方块。资源原始编辑入口为此 Python 脚本，动画中胸鳍举放和背部盖片可独立修改。外部参考无任何资产打包。

# 裂隙彼岸｜专属暮色

只在裂隙彼岸使用独立的客户端天空定义。取消标准云层，让浮岛轮廓更清楚；夜色的雾保留四种群系各自的色差，保留原版星辰，不加橙色日出幕。没有全局资源覆盖、附加着色器、额外每帧几何或光源改写。不会改变维度 ID、生物群系、地形、传送、天空亮度和刷怪条件。

独立 Java 17 雾色曲线边界、单调性测试通过。运行接口来自 Forge 的客户端 [RegisterDimensionSpecialEffectsEvent](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.x/src/main/java/net/minecraftforge/client/event/RegisterDimensionSpecialEffectsEvent.java)，并用当前缓存的 Forge 47.3.0 JAR 核对参数。真实专服加载、客户端固定机位对照以及重登仍需验收；不以数学测试代替画面。

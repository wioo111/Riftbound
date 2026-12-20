# 洞穴跌水候选（#61）

从 #110 迁移封闭水窗，从 #171 迁移端点预检，仅使用 Riftstrata 命名。候选接线只有一个局部特征；不启用旧草稿的其他地貌。两个湿体均在读回完整的 13 格包壳后写入，目标区块不跨边界，不尝试加工旧地形升级区块或有结构记录的区块。通道两端各需脚底承重、两格净空，并有宿主群系。局部通行检查不证明能连到远处开放洞穴。

Java 17.0.21.1 同一独立回归用例：未修前接受缺少承重的外端 `-1:-3:2:-1`，修后通过 65 项端点、宿主对照和区块限界检查。原几何回归亦通过：13 格封壳、2 格水、10 个外侧湿面、15 项目标占用、13 项壳缺失。命令：

```sh
javac --release 17 -d /tmp/cascade src/main/java/dev/riftstrata/world/landforms/CaveCascadeShape.java tools/world/{CaveCascadeShapeCheck,EgressRegression}.java
java -cp /tmp/cascade dev.riftstrata.world.landforms.CaveCascadeShapeCheck
java -cp /tmp/cascade dev.riftstrata.world.landforms.EgressRegression
```

尚未在新命名候选构建 Forge 完整包、查到自然生成落点、测试流体重载或进行三种子和原版生存往返。保持 Draft，避免与其他地貌注册变更覆盖合入。

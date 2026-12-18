# Riftbound 长期开发规范

Riftbound 是面向 Minecraft Java Edition 单人生存的大型 Boss 模组。固定基线为 Minecraft 1.20.1、Forge 47.3.0、Java 17、GeckoLib Forge 4.8.6、ForgeGradle、Blockbench 兼容模型和 Python 资源生成工具。保留霜岩守卫、裂隙鳐、已确认机制与旧世界兼容性。变更加载器、游戏版本或已确认机制须有用户明确授权。

## 每轮开发

1. 读取本文件及下列七份项目文档，查看当前 Git 状态、目标 Boss 六份档案和其余 Boss 的机制基线。接续已有改动，保留既有资源、测试证据和发布记录。
2. 新 Boss 开始于联网调研。记录来源、许可和适配判断，补齐设计、机制对比、资源清单、平衡参数和可执行测试。
3. 原创三维几何、骨骼、UV、材质、发光层和动作独立入库。动作、预警、伤害和音效对齐服务端时间轴。
4. 实现注册、战斗、存档和可重复的单人生存闭环。重复技术需求优先复用现有实现，在至少两个 Boss 有同类需求时提取公共组件。保留独立选招和核心玩法。
5. 在专用测试存档内运行自动检查和客户端验证。用正式 JAR 在干净 Forge 实例完成实机验收，保留截图、连续录像和日志。复现问题、修复后重测。
6. 更新注册表、路线图、相关 Boss 档案和适用的 README、测试报告、更新日志、已知问题。交付前核对证据对应的版本、提交、JAR 散列和测试方式。

## 项目文档

- [Boss 开发流程](docs/BOSS_DEVELOPMENT.md)
- [技术架构](docs/TECHNICAL_ARCHITECTURE.md)
- [美术与动画生产](docs/ART_PIPELINE.md)
- [战斗设计与机制对比](docs/COMBAT_DESIGN.md)
- [测试与实机验收](docs/TESTING.md)
- [路线图](docs/ROADMAP.md)
- [Boss 注册表](docs/BOSS_REGISTRY.md)

## Git 与事实记录

正式 Boss 使用独立的 `feature/vX.Y.Z-boss-name` 分支和独立 PR，默认草稿。仅按用户已授权的里程碑合并，其余版本提交 PR 后等待评审。历史发布、标签、JAR 及证据以原版本留存。记录观察结果、自动操作、真人体验和待验证项各自对应的证据。未完成的占位资源不得进入正式交付。优先把大型缓存、录像和临时世界放在工作区内。

# Boss 注册表

| Boss 与实体 ID | 版本与状态 | 依赖及来源 | 设计与证据 | 遗留问题 |
| --- | --- | --- | --- | --- |
| 霜岩守卫 `riftbound:froststone_guardian` | 0.1.0-alpha 加入，0.2.0 扩展生存机制，0.3.0 有回归 | [固定环境](TECHNICAL_ARCHITECTURE.md)，原创程序化模型、动画和纹理，使用原版音效 | [档案](bosses/froststone_guardian/)、[0.2.0 证据](../evidence/v0.2.0/)、[0.3.0 同场](../evidence/v0.3.0/screenshots/both_1350.png) | 完整生存采集、实做合成、真人体验与性能缺少证据；台阶可能遮住预警 |
| 裂隙鳐 `riftbound:rift_ray` | 0.3.0 有安装 JAR 及历史实机证据，0.3.1 有未提交变更 | [固定环境](TECHNICAL_ARCHITECTURE.md)，原创程序化模型、动画、纹理及四种合成音效 | [档案](bosses/rift_ray/)、[0.3.0 证据](../evidence/v0.3.0/)、[测试报告](../TEST_REPORT.md) | 鳐翅用途、低顶行为、近景遮挡和性能；0.3.1 须独立验证 |

`riftbound:ray_pup` 为裂隙鳐召唤物，与裂隙鳐共享档案。

每次开发在对应档案记录版本、分支或提交、技术依赖、来源与许可、结果及证据链接、遗留问题。状态至少能区分设计中、实现中、开发客户端已验证、正式包已验证和已交付。工作区或草稿 PR 的改动单列。

0.4.0 草稿 · 克苏鲁之眼 `riftbound:eye_of_cthulhu` 与克苏鲁之仆 `riftbound:servant_of_cthulhu`。[档案](bosses/eye_of_cthulhu/) · [CC BY 4.0 来源](../art/eye_of_cthulhu/ATTRIBUTION.md) · [单人实测](../evidence/v0.4.0/)。

0.5.0 草稿 · [世界吞噬怪](bosses/eater_of_worlds/) 及体节、魔唾液。[实测](../evidence/v0.5.0/)与[来源](bosses/eater_of_worlds/research.md)。

0.6.0 草稿 · 独眼巨鹿 `riftbound:deerclops`。共用实体保存普通、尸体和复活状态。[调研](bosses/deerclops/research.md) · [生态](bosses/deerclops/design.md) · [战斗](bosses/deerclops/combat.md) · [美术](bosses/deerclops/assets.md) · [平衡](bosses/deerclops/balance.md) · [实机](bosses/deerclops/test_plan.md)。正式 JAR 通过自动操作，真人体验待测。

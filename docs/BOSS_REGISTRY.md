> **0.15.2** · [十位 Boss 的空间出场与裂隙鳐波浪](SUMMON_EFFECTS.md) · [实机分帧](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.15.2/README.md)

> **0.15.1** · [十种召唤光效和六种回应动作](SUMMON_EFFECTS.md)。出场结束时按动作给予短暂增益。

> **0.15.0 开发候选**　[四处结构共鸣、十套出场与安装说明](ARRIVALS_0.15.md) · [测试与性能记录](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.15.0/README.md)

> **0.14.0 开发候选**　[十个 Boss 召唤条件、装置搭法与自然遭遇](SUMMONING_0.14.md) 已更新。下方 0.13.0 及更早版本链接和玩法按历史保留。

# Boss 注册表

本表的发布基线为 [0.12.0 合体版](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/docs/releases/0.12.0-unified.md)。十个 Boss 已进入同一安装包；独立机制证据见各档案。尚未完成的 0.13.0 验收不记为通过。

| Boss 与实体 ID | 版本与状态 | 依赖及来源 | 设计与证据 | 遗留问题 |
| --- | --- | --- | --- | --- |
| 霜岩守卫 `riftstrata:froststone_guardian` | 0.1.0-alpha 加入，0.2.0 扩展生存机制，0.3.0 有回归 | [固定环境](TECHNICAL_ARCHITECTURE.md)，原创程序化模型、动画和纹理，使用原版音效 | [档案](bosses/froststone_guardian/)、[0.2.0 证据](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0)、[0.3.0 同场日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/trials.log) | 完整生存采集、实做合成、真人体验与性能缺少证据；台阶可能遮住预警 |
| 裂隙鳐 `riftstrata:rift_ray` | 0.3.0 俯冲，0.3.1 转为裂隙波，0.4.0 有回归 | [固定环境](TECHNICAL_ARCHITECTURE.md)，原创程序化模型、动画、纹理及四种合成音效 | [档案](bosses/rift_ray/)、[0.3.0](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0)、[0.3.1](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1) | 鳐翅用途、低顶行为、近景遮挡和性能 |
| 克苏鲁之眼 `riftstrata:eye_of_cthulhu` | 0.4.0 预览，有自动操作实机证据 | [固定环境](TECHNICAL_ARCHITECTURE.md)，适配用户提供的 GLB 与 PNG，见 [素材署名](../art/eye_of_cthulhu/ATTRIBUTION.md) | [档案](bosses/eye_of_cthulhu/)、[0.4.0 证据](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0)、[测试报告](../TEST_REPORT.md) | 近景遮挡、真人难度、完整材料采集和多人测试 |
| 独眼巨鹿 `riftstrata:deerclops` | 0.6.0-dev | [固定环境](TECHNICAL_ARCHITECTURE.md)，现有方块几何及可编辑资源源代码 | [档案](bosses/deerclops/)、[测试记录](bosses/deerclops/test_plan.md) | 完整生存、复杂地形、卸载组合和性能验收 |
| 史莱姆王 `riftstrata:king_slime` | 0.12.0 合体版已交付；独立客户端与存档证据已核 | 原作资料用于机制对照，独立生成可编辑几何和动画 | [档案](bosses/king_slime/) | 正式生存、视觉和性能待核 |
| 世界吞噬怪 `riftstrata:eater_of_worlds` | 0.12.0 合体版已交付；已有分裂与旧档跟随证据 | [Fixed v0.12.0 release](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/docs/releases/0.12.0-unified.md) | [Design and evidence](bosses/eater_of_worlds/) | 第一次发现与击杀、奖励重用 |
| 克苏鲁之脑 `riftstrata:brain_of_cthulhu` | 0.12.0 合体版已交付；真身、守卫、读档已有独立证据 | [Fixed v0.12.0 release](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/docs/releases/0.12.0-unified.md) | [Design and evidence](bosses/brain_of_cthulhu/) | 原版装备连续召唤、战斗与配方 |
| 毁灭者 `riftstrata:the_destroyer` | 0.12.0 合体版已交付；身体与探测怪存档已有独立证据 | [Fixed v0.12.0 release](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/docs/releases/0.12.0-unified.md) | [Design and evidence](bosses/the_destroyer/) | 夜间战斗、机械蠕虫配方发现、奖励平衡 |
| 成年幻海妖龙 `riftstrata:eidolon_wyrm` | 0.12.0 合体版已交付；真三轴游动、阶段与读档已有证据 | [Fixed v0.12.0 release](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/docs/releases/0.12.0-unified.md) | [Design and evidence](bosses/eidolon_wyrm/) | 普通装备深水往返和重复召唤 |
| 月亮领主 `riftstrata:moon_lord` | 0.12.0 合体版已交付；破眼、击杀与重启证据已核 | [独立原创建模与许可记录](bosses/moon_lord/assets.md)，真眼 `riftstrata:moon_true_eye` | [设计](bosses/moon_lord/design.md) · [验收](bosses/moon_lord/test_plan.md) | 末地符文召唤、三眼后开放核心，继承原魔力池 |


`riftstrata:ray_pup` 为裂隙鳐召唤物，与裂隙鳐共享档案。

每次开发在对应档案记录版本、分支或提交、技术依赖、来源与许可、结果及证据链接、遗留问题。状态至少能区分设计中、实现中、开发客户端已验证、正式包已验证和已交付。工作区或草稿 PR 的改动单列。

0.4.0 草稿 · 克苏鲁之眼 `riftstrata:eye_of_cthulhu` 与克苏鲁之仆 `riftstrata:servant_of_cthulhu`。[档案](bosses/eye_of_cthulhu/) · [CC BY 4.0 来源](../art/eye_of_cthulhu/ATTRIBUTION.md) · [单人实测](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0)。


0.7.0 在霜岩守卫、裂隙鳐和克苏鲁之眼的既有奖励上新增魔力用途。后续 Boss 奖励依 [玩家成长架构](progression/architecture.md) 接入同一魔力池。

克苏鲁之脑开发版 `riftstrata:brain_of_cthulhu` 与血瞳守卫 `riftstrata:brain_guard`：实体名册、两阶段与困难镜像采用独立实现。见[档案](bosses/brain_of_cthulhu/)及[测试](bosses/brain_of_cthulhu/test_plan.md)。

0.11.0 开发分支：成年幻海妖龙 `riftstrata:eidolon_wyrm` 与幼年幻海妖龙 `riftstrata:eidolon_young`。见[档案](bosses/eidolon_wyrm/)；实机证据与集成状态单独核验。

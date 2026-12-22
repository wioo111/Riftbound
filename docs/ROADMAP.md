> **0.19.1 · 正式发布与真实验收**：已将百工奇术、诸界寻踪、长夜无归整合进一个 JAR，修复实测发现的棱晶弩问题；[补验报告](crafts/QA-0.19.1.zh-CN.md)与[正式 Release](https://github.com/wioo111/Riftstrata/releases/tag/v0.19.1)可查。尚未验收的自然箱正例、完整真人路线等继续循原 Issue 逐项验证，不变更已有历史里程碑。

> **0.19.0 · 百工奇术**：与诸界寻踪和长夜无归统一安装。按审核编号 [117条配方](crafts/recipe-matrix.csv) 和 [47项交互](crafts/interaction-matrix.csv) 落地，不为凑数增加独立系统。

> **0.18.0 · 诸界寻踪 × 长夜无归**：在现有单一模组上增加原版地图与召唤物寻踪、三类村庄、血月、八种异种、一次性床返程与原版场景交互。保留旧进度，细节见[生存补充](world/WAYFINDING_LONG_NIGHT_GUIDE.zh-CN.md)及[验收边界](world/WAYFINDING_LONG_NIGHT_QA.zh-CN.md)。

> **0.17.0 · 荒野遗咒**：聚落、居民、遗物、武器与旧功能回归纳入单一 Forge JAR。原有版本与测试证据保留；实测边界见[集成记录](world/WILDERNESS_INTEGRATION.zh-CN.md)。

> **0.15.2** · [十位 Boss 的空间出场与裂隙鳐波浪](SUMMON_EFFECTS.md) · [实机分帧](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.15.2/README.md)

> **0.15.1** · [十种召唤光效和六种回应动作](SUMMON_EFFECTS.md)。出场结束时按动作给予短暂增益。

> **0.15.0 开发候选**　[四处结构共鸣、十套出场与安装说明](ARRIVALS_0.15.md) · [测试与性能记录](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.15.0/README.md)

> **0.14.0 开发候选**　[十个 Boss 召唤条件、装置搭法与自然遭遇](SUMMONING_0.14.md) 已更新。下方 0.13.0 及更早版本链接和玩法按历史保留。

# Riftstrata 路线图

以仓库审查时的源码与已保存证据为准。远端合并和发布以实际 PR 与版本记录确认。

| 版本 | 内容 | 仓库状态与验收 |
| --- | --- | --- |
| 0.1.0-alpha | 霜岩守卫原型 | Git 基线 `3aeb02c`；[早期客户端截图](../evidence/singleplayer/) |
| 0.2.0 | 霜岩守卫阶段、地面技能、召唤和奖励 | `e366368`；[PR #1](https://github.com/wioo111/Riftstrata/pull/1)、[安装 JAR](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/artifacts)、[历史记录](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0) |
| 0.3.0 | 裂隙鳐巡航俯冲、蜕变、同场回归 | `ea5b920`；[Issue #2](https://github.com/wioo111/Riftstrata/issues/2)、[安装 JAR](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/artifacts)、[历史记录](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0) |
| 0.3.1 | 裂隙鳐裂隙波与安全通道 | [安装 JAR](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/artifacts)、[验收证据](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1) |
| 0.4.0 预览 | 共享飞行追击、克苏鲁之眼与奖励 | [飞行追击 PR #5](https://github.com/wioo111/Riftstrata/pull/5)、[新 Boss PR #6](https://github.com/wioo111/Riftstrata/pull/6)、[安装 JAR](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/artifacts)、[验收证据](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0) |
| 0.6.0-dev | 独眼巨鹿、原版优先和低频世界遭遇 | [设计档案](bosses/deerclops/)、[测试进度](bosses/deerclops/test_plan.md) |
| 0.12.0 | 十个 Boss、三类世界扩展、玩家成长与装备整合 | [统一发布 PR #32](https://github.com/wioo111/Riftstrata/pull/32)、[合体 JAR](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/artifacts)、[发布验收](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/docs/releases/0.12.0-unified.md) |
| 0.13.0 候选 | 十 Boss 生存引导、双地下群系、远古矿车路线和深海往返 | [#34](https://github.com/wioo111/Riftstrata/issues/34)、[#35](https://github.com/wioo111/Riftstrata/issues/35)、[#36](https://github.com/wioo111/Riftstrata/issues/36)、[#33](https://github.com/wioo111/Riftstrata/issues/33)。四项正式改动已合入 [PR #41](https://github.com/wioo111/Riftstrata/pull/41)，已发布 [v0.13.0-rc.1 单 JAR](https://github.com/wioo111/Riftstrata/releases/tag/v0.13.0-rc.1)；[新手教程](PLAYER_GUIDE.zh-CN.md)。其余战斗与性能验收继续。 |
| 后续 Boss | 角色与版本待任务明确 | 依次完成调研、差异化、资源、行为、生存闭环、实机和独立 PR |

## 待接续

- 架构冻结为原版优先、内容独立与最小公共能力。取消独立四季、温度、精神值、生态、阵营、全局营地扫描、科技树、数据库、通用脚本语言及额外设置菜单。
- 独眼巨鹿先落实雪地降雪夜间遭遇与敌对信号弹、战斗阶段、原版冻结、可控建筑破坏及尸体复活。纯装饰和节日内容暂缓。开发版测试与后续发布验收见 [独眼巨鹿测试档案](bosses/deerclops/test_plan.md)。
- 世界吞噬怪 0.5.0 保持独立功能分支；轨迹历史保留在该 Boss 自身，等待真实复用需求。

- 霜岩守卫补齐从材料采集到击杀、实际合成的完整生存证据，检查地面预警与第一人称遮挡。
- 裂隙鳐补齐鳐翅用途，延续波带地形边界、旧档和同场回归。
- 后续正式交付补齐不同装备、真人测试和可复核性能采样。新 Boss 接入统一检查并增补其本轮测试证据。

详细状态见 [Boss 注册表](BOSS_REGISTRY.md)、[历史测试报告](../TEST_REPORT.md) 和 [已知问题](../KNOWN_ISSUES.md)。

0.4.0 独立分支已接入克苏鲁之眼。重点复核困难四连冲、近景遮挡、夜战可读性和真人难度。


## 0.7.0 玩家成长

[成长设计](progression/design.md) · [验收矩阵](progression/test_plan.md) · [数值与实测](progression/balance.md)

成长分支接入主线已有的霜岩守卫、裂隙鳐、克苏鲁之眼与独眼巨鹿。世界吞噬怪已通过 [PR #7](https://github.com/wioo111/Riftstrata/pull/7) 合入主线，独眼巨鹿战斗扩展沿用同一调度与资源约定。未来的 Boss 奖励调用统一魔力接口，成长数据和原版进度也可作为自然遭遇的资格条件。

克苏鲁之脑（计划 0.9.0）：地下主动召唤、清除守卫解锁真身、瞬移与困难镜像、可合成错位法器；[设计](bosses/brain_of_cthulhu/design.md)。正式发布随本批整合状态确认。

- 0.11.0 成年幻海妖龙接入原版深海手动召唤、三维轨迹和魔力推进，路径同毁灭者共用，血池、技能、奖励独立。见[验收状态](bosses/eidolon_wyrm/test_plan.md)。

月亮领主：开发分支 0.12.0-dev 已实现末地召唤、额/掌弱点、真眼、核心与魔力奖励。[验收矩阵](bosses/moon_lord/test_plan.md)记录自动验证与实机差距。

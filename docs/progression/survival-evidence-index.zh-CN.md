# 生存路线与装备｜验收记录

## 当前版本：可复跑的静态门槛

`python tools/check_survival_unlocks.py` 实际逐一核 12 条掉落→配方书路线、22 个现有配方、机械蠕虫材料配比与生命/魔力成长限额。在原版工具台、原版物品和同一生命/魔力池内工作。较旧草稿 #38 仅改了机械棱镜→棱镜长枪及冰川之心→凛冬裂刃两个配方书解锁 JSON；这两文件完整映射到现行主线。暗影鳞片本身能解锁既有机械蠕虫和换钻配方，三项反例和一项正对照验证「单材料足够」检查不会把附加材料/数量误判。

## 原始记录保留在历史提交

[路线、方法、子批次及原设备测试限制](https://github.com/wioo111/Riftstrata/blob/5c96df47a72ccc1b83fb79e54f2347adc118c7e8d2fe7b30a522d499c9d6e94e/docs/progression/survival-v013.md)；[原始证据目录](https://github.com/wioo111/Riftstrata/tree/5c96df47a72ccc1b83fb79e54f2347adc118c7e8d2fe7b30a522d499c9d6e94e/evidence/v0.13-survival-a)；[历史夹具](https://github.com/wioo111/Riftstrata/tree/5c96df47a72ccc1b83fb79e54f2347adc118c7e8d2fe7b30a522d499c9d6e94e/tools/fixtures/progression)。历史草稿 538 个 evidence 文件和 11 个工具文件保留在原提交，不重打包、不修改散列、不把旧产物冒充当前发布。[逐文件永久链接](historical-survival-evidence-files.tsv)覆盖538个去重证据路径、89个子目录；按原 PR 文件列表生成，并在该固定提交上逐子目录实际抽查一件，89件全部存在。这里恢复一份与现行命名兼容的静态检查脚本；旧驱动固定到其原包和记录，不能直接套到新包。

旧自动策略矩阵目标 180 键。27 份正式 CSV 表 150 个唯一键；[月亮领主最后批次](https://github.com/wioo111/Riftstrata/blob/5c96df47a72ccc1b83fb79e54f2347adc118c7e8d2fe7b30a522d499c9d6e94e/evidence/v0.13-survival-a/v8-window-11-moonm50119/README.md)补 5，合计 **155**（88 胜、30 角色死亡、37 策略超时）。[普通克苏鲁之脑干洞补测](https://github.com/wioo111/Riftstrata/blob/5c96df47a72ccc1b83fb79e54f2347adc118c7e8d2fe7b30a522d499c9d6e94e/evidence/v0.13-survival-a/w13-dry-cave-brain-six-supplement/README.md)另 6（2 胜、4 超时），不并入原正式母表。基线区分为正式 155、独立补测 6、仍缺对等有效结果 19：世界吞噬怪 18，以及种子 −50119 月亮领主铁装 1。环境受控、输入是自动策略，结果用于筛查，不是玩家成功率，也不是当前改名版测试。相比原工作表不补记被排除的重试。

## 当前候选：同一新生存角色首领路线

[出生至逐段自然探索与准备证据](../world/immersion/0.20.0-twelfth-candidate/native-first-boss34/)保持同一真实角色 UUID。当前私有候选 a5be27b2 实际从自然裂谷的原封印触发世界吞噬怪，使用已获得的铁剑、盾牌和铁护腿完成 66 次真实命中，Boss 死亡归于该角色，拾取 9 个暗影鳞片、1 件旗帜图案，首次解锁机械蠕虫配方；[真实战斗证据](../world/immersion/0.20.0-twelfth-candidate/native-first-boss34/eater-fight-r6/README.md)。[重登并原梯返回](../world/immersion/0.20.0-twelfth-candidate/native-first-boss34/eater-return-r7/README.md)实际保持全部奖励和配方，原封印已消耗，无重复掉落，满血返回地表。夹具沿独立核实的自然路线进行原生生存操作，没有给物品、传送或召唤指令；这不等于无提示真人自然发现。

当前仍待：使用奖励的实际原版配方操作；新生存角色无提示真人自然发现；当前单包证实死亡/满上限与失败只扣应扣的资源；三武器在同距离同敌种下的实伤、盾挡、魔耗和耐久分开测。历史 180 矩阵缺失键不以此独立新路线冒填。任何一项无法复现都保留原来的待验状态，不重平衡来追求旧自动策略胜率。

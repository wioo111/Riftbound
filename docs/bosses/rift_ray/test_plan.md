# 裂隙鳐 · 测试计划与结果

| 范围 | 0.3.0 历史证据 |
| --- | --- |
| 正常召唤、和平、低顶、重复使用、召援与撤回 | [场景日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/trials.log) |
| 首冲、二连、三连、盾挡、避让、反击 | [场景日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/trials.log)、[调位日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/arc.log) |
| 墙、树、台阶及扫掠边界 | [场景日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/trials.log) |
| 冲刺后重载与蜕变前后重载 | [冲刺](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/before.log)、[蜕变前段](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/after.log)、[蜕变后段](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/finish.log) |
| 专属掉落、首次进度、与守卫同场 | [场景日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/trials.log) |
| 第一人称完整战斗 | [开发客户端自动操作日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/duel.log)，以命令开战 |
| 正式 JAR 独立 Forge 实例 | [两次进入并保存同一存档的日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/solo.log) |

0.3.1 有开发客户端的 [裂隙波采样](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/waves.log)、[重载采样](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/resume.log)、[旧档采样](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/legacy.log) 和 [自动操作战斗日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/duel.log)。运行 `tools/check_waves.py` 复核；0.4.0 飞行追击阶段另有 [回归证据](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0-dev)。

下一次正式验收补测从工作台到完整击杀的路线、鳐翅实际用途、装备组、真人体验和可复核帧率。0.3.1 单列新测试，覆盖波带各阶段及每波命中上限、安全通道宽度、击杀幼鳐后的实时变化、无通道时降级、旧家族召唤物清理和存档迁移。按 [测试规范](../../TESTING.md) 使用正式安装 JAR 和专用世界。

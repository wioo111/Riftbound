# 霜岩守卫 · 测试计划与结果

| 场景 | 历史结果 |
| --- | --- |
| 旧版世界副本、命令、刷怪蛋、霜岩印记及重复召唤反馈 | 0.2.0 开发客户端验证；旧实体载入为 123 生命，首招砸地 |
| 伤害、闪避、石墙、冰甲、觉醒与后续技能 | 0.2.0 分项探针、逐 tick 断言和截图 |
| 死亡、冰川之心、破冰者与凛冬裂刃 | 0.2.0 分项探针，击杀验证使用预设剩余生命 |
| 连续重击时存档并重启 | 0.2.0 恢复相同 UUID、生命、阶段，未重播技能 |
| 与裂隙鳐同场，旧档与技能回归 | 0.3.0 的日志与同场截图 |

`python tools/verify_bosses.py history` 复核 0.2.0、0.3.0 和 0.3.1 守卫日志。0.3.1 保留 [分项日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/suite.log) 与 [重载日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/reload.log)，0.4.0 飞行追击阶段另有守卫回归。

下一次正式验收从采集与实际合成开始，执行完整生存击杀、真人近远程与不同装备测试。补测台阶预警、近景遮挡、正式 JAR 各技能及帧率。使用专用世界，按 [统一测试流程](../../TESTING.md) 复测。

[0.2.0 证据](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0) · [0.3.0 回归](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/suite.log) · [已知问题](../../../KNOWN_ISSUES.md)

# R8 自然血月夜时钟与生态复核（部分通过）

专用新世界种子 2，R8 完整候选 SHA256 cdbf952e0a5f0efef2c4dcdcee72c46168440c6d95e69c71e20678b2a125af97。真实日时钟从 0 到 15001，没有修改日时或刷怪规则。白天旁观，日时 11000 在自然露天位置以普通生存角色和披露的初始装备进入。观察到 11500 血月预兆与声音、13000 实际开始，标记异种从 0 增至 4，保持局部上限；14600 有自然空位后补至 4。冷档保存三温迪戈及一虚灵；角色剩余 17.9436 HP、盾牌耐久损耗 147，四维度正常保存、Java 退出 0、无强制区块。

原始观察器总体 HOLD，因为实际事件实体存在，但没有 Forge MobSpawnEvent.FinalizeSpawn 回调。生产文件直接调用 mob.finalizeSpawn；核对 Forge 原生包装后，当前源码在事件生成处接入 ForgeEventFactory.onFinalizeSpawn，并尊重显式 spawn cancellation。该兼容修复尚未独立完成原生对照，不将上述实际血月生态记为完整验收。自然事件生成有证据；普通夜间 NATURAL 概率、深夜至黎明、真实客户端、无提示真人体验均未由本实验验证。

原始日志摘要见 JSON，原始日志 SHA256 409afafde56c885618110119e8026f5eddfc95f5ae5ba032790e296b93406ae3，原始回执 SHA256 647190fbc5c0c409aa376e11dacd2e423fef257a0e7f21f5fed6ed1f18bd4365。

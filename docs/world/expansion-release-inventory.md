# Riftbound 世界扩展｜单 JAR 交付清点

提交给玩家的安装文件始终只有一个。沿用原来的单 JAR 工具生成，再用 `tools/check_expansion_inventory.py` 对最终文件和独立构建记录做只读清点。检查实际根模组、版本、唯一内嵌 GeckoLib、内嵌 McLib 和许可、重复文件及误入包的原素材。保留历史安装档，不覆盖旧附件。

基线十 Boss 永远必需；三个 #64 Boss 和独立的血肉墙 #79 分别表决进入或排除。四者都通过必要实测时数量为 **14**，也允许部分排除的可用阶段候选。每个排除项必须具名并写明真实原因；不能用半个 Boss 资源冒充已经接入，也不能以 13 的历史清单遗漏血肉墙。不要为凑数量提前合入。工具判定实际包内有无各 Boss 编译类、掉落文件和双语登记，不会把文件存在写成游戏中注册、能打或能掉落。

候选范围示例（四者都已通过后才用；文件名、版本和哈希应与真实候选一致）：

```text
python tools/check_expansion_inventory.py riftbound-0.25.0-complete.jar \
  --version 0.25.0 --expected-sha256 <独立构建所得完整哈希> \
  --ship sky_whale --ship crystal_matriarch --ship court_lord --ship wall_of_flesh
```

不能交付某只时，将它的 `--ship` 换成 `--exclude "实体ID=尚缺的具体实测"`。清点结果附实际 SHA-256、大小、版本及逐 Boss 线索。另列独立构建提交、真实载入、更新存档、生成和实战证据；这个工具不替代它们。

已用真实的 v0.16.0 合体候选复核得到 10 个基线 Boss。十个隔离反例检出哈希错、版本错、范围漏报、历史 Boss 缺文件、原网格误放、额外模组、嵌入依赖损坏、只放了新 Boss 部分文件以及重复文件。

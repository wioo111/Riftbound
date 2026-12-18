# 技术架构

## 固定环境

| 组件 | Riftbound 基线 |
| --- | --- |
| 游戏与加载器 | Minecraft Java Edition 1.20.1、Forge 47.3.0 |
| Java 与映射 | Java 17、official 1.20.1 mappings |
| 构建 | Gradle Wrapper 8.8、ForgeGradle 6.0.54 |
| 动画运行库 | GeckoLib Forge 4.8.6，独立安装 |
| 资源制作 | Blockbench 兼容 Bedrock/GeckoLib JSON、Python 3.11+ 与 Pillow |
| 主要场景 | 单人生存，本地集成服务端 |

配置见 [gradle.properties](../gradle.properties)、[build.gradle](../build.gradle)、[mods.toml](../src/main/resources/META-INF/mods.toml) 和 [Wrapper](../gradle/wrapper/gradle-wrapper.properties)。运行时元数据的接受区间用于依赖加载。验收始终使用上表精确版本。

## 模块边界

| 位置 | 职责 |
| --- | --- |
| `Riftbound.java` | Forge DeferredRegister 管理实体、物品、音效，绑定属性和创造标签页 |
| `FroststoneGuardian`、`RiftRay`、`RayPup` | 实体、目标选择入口、属性、同步数据、Boss 条、死亡和召唤物管理 |
| `combat/Action`、`Decision`、`Strike`、`Encounter` | 霜岩守卫技能表、选招、几何判定和服务端调度 |
| `combat/RayAction`、`RayFlight`、`RayEncounter` | 裂隙鳐动作、飞行碰撞和状态机。0.3.1 工作区另有 `RiftWave` |
| `*Animations`、`client/*Renderer`、`client/Warnings` | GeckoLib 资源绑定、骨骼播放、材质、预警和表现 |
| `src/main/resources/assets/riftbound`、`data/riftbound` | 客户端资源和服务端数据包 |
| `tools`、`src/probe` | 资源生成、归档检查、专用客户端探针及日志断言 |

服务端决定目标、移动、阶段、锁定、冷却和命中。客户端消费同步数据绘制动作、特效和预警。新技能应共享可复用的判定参数，音效和特效使用同一时间轴。先用现有组件解决需求。同一技术需求在两个 Boss 出现时评估公共实现，保留各自的选招、阶段和特色机制。

## 存档契约

- 保留 `riftbound` 命名空间以及已发布的实体、物品、进度、配方和既有资源标识的兼容性。字段改名或语义变化时提供旧值读取、默认值和迁移断言。新增临时实体管理归属、数量上限、超时及主人消失后的清理。
- 守卫读取早期 `SlamNext`，保留生命、阶段、冰甲、动作历史和技能冷却。中途保存以恢复时间代替未完成动作，避免加载重播攻击。
- 裂隙鳐保存 `RaySecond`、`Molted`、可选 `MoltAge` 和 `Refocus`。0.3.0 的未完成冲刺在重载后取消，保留蜕变进度，清理旧幼鳐。后续状态变动须用真实旧档副本验证。
- 测试覆盖 UUID、生命、阶段、物品和进度，检查攻击中途、转换前后、召唤物存在时保存退出。检测重复伤害、重复发奖和孤立召唤物。

`encounter/EncounterScheduler` 与 `EncounterSavedData` 按维度保存预警玩家、生成点、活跃 UUID、期限、退款和冷却。巨鹿使用 riftbound_winter 键，不强制加载离开的区块。事件十分钟后过期，过期实体重载后自退。DeerEncounter 负责雪夜、召唤点、建筑与防寒。Deerclops 同步动作、年龄、尸体、复活和晶体存量。战斗与结构判定均由服务端执行。

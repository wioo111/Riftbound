# 史莱姆王：原作与适配

查阅日期：2026-12-18。参考 Terraria 当前电脑版规则，参考资料用于核实游戏行为，不引入原版媒体。

| 来源 | 做了什么 | Riftstrata 取舍 |
| --- | --- | --- |
| [Re-Logic 1.4.5 公告](https://forums.terraria.org/index.php?threads%2Fterraria-1-4-5-bigger-boulder-available-now.145773%2F=) | 版本背景、弹跳坐骑和新 Boss 音乐 | 复用 Minecraft 自有史莱姆音效，不分发 Terraria 音频。 |
| [Re-Logic Journey’s End 总结](https://forums.terraria.org/index.php?threads%2Fthere-back-again-a-summary-of-journeys-end.87997%2F) | 曾修复复活点连传、地下小史莱姆无限产出 | 没有有效目标就停止追击，限量召唤且小怪无掉落及经验。 |
| [官方维基：King Slime](https://terraria.wiki.gg/wiki/King_Slime) | 弹跳、缩体、不可达传送、损血产小怪，专家难度才有带刺分支 | 保留上述战斗选择。原作某些情况允许直接覆盖目标；MC 必须有完整碰撞空间和干燥承载面，失败取消。 |
| [官方维基：Slimy Saddle](https://terraria.wiki.gg/wiki/Slimy_Saddle) | 早期机动奖励 | 转为落地后主动蓄一次短跳的耐久道具；不创建新坐骑 AI、骑乘网络协议或新的成长点数。 |

**局部史莱姆雨：本轮不自动启动。** 原作以随机世界事件和击杀计数开启 Boss；Minecraft 沼泽已有受月相影响的史莱姆刷新。测试/调研路线为满月与新月沼泽对照，沼泽史莱姆球提供制作召唤物的自然入口，人工挑战全月相可行。以后若实测需要局部事件，只经 EncounterScheduler 和 EncounterSavedData 做低频预算；不接管全局天气、不为刷怪计分建立扫描器。无外部网格、纹理、音乐或代码入库。

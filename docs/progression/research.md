# 玩家成长调研

查阅于 2026-12-18，目标运行时为 Minecraft 1.20.1、Forge 47.3.0。

- Terraria 的洞穴生命水晶永久提高生命上限，魔力水晶以夜间坠星为原料，提供九次成长。采用探索与永久成长循环，使用 Minecraft 的每心 2 HP，并辅以紫水晶、青金石这两条已有采集线。使用自主像素贴图及三维模型。[生命水晶](https://terraria.wiki.gg/wiki/Life_Crystal) · [魔力水晶](https://terraria.wiki.gg/wiki/Mana_Crystal) · [魔力、恢复及夜间资源](https://terraria.wiki.gg/wiki/Mana)
- Terraria 为快速回蓝药水加入随时间减轻的魔法输出惩罚。Riftstrata 将其接入原版状态效果，由牛奶清除。[恢复药水](https://terraria.wiki.gg/wiki/Recovery_potions)
- Minecraft 的生命属性、吸收及护甲各有独立结算。生命成长以固定 UUID 的 ADDITION 修饰实现。魔法武器的投射物伤害保留护甲及保护附魔的收益，平衡记录区分面板伤害与实扣生命。[1.20.1 Attributes](https://mappings.dev/1.20.1/net/minecraft/world/entity/ai/attributes/Attributes.html) · [CombatRules](https://mappings.xhyrom.dev/1.20.1/net/minecraft/world/damagesource/combatrules)
- Forge Capability 适合持久化玩家数据。死亡克隆与末地返回须区分。客户端从单向网络消息读取视图，Forge HUD Overlay 使用原版右侧布局。[Capability](https://docs.minecraftforge.net/en/1.20.x/datastorage/capabilities/) · [SimpleImpl](https://docs.minecraftforge.net/en/1.20.x/networking/simpleimpl/) · [1.20.1 Overlay](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.1/src/main/java/net/minecraftforge/client/gui/overlay/VanillaGuiOverlay.java)
- 使用原版放置与生物群系过滤，结构掉落通过可叠加 Forge GLM，无需覆盖原版表。原版酿造台通过 Forge BrewingRecipeRegistry 注册变换。[BiomeModifier](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.1/src/main/java/net/minecraftforge/common/world/ForgeBiomeModifiers.java) · [全局战利品修饰器](https://docs.minecraftforge.net/en/1.20.x/resources/server/glm/) · [BrewingRecipeRegistry](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.1/src/main/java/net/minecraftforge/common/brewing/BrewingRecipeRegistry.java)
- Ars Nouveau 将恢复与装备关联，Iron's Spells 'n Spellbooks 将魔力与施法冷却关联。Riftstrata 保留单池，随装备及环境派生上限和恢复，不采纳额外法术按键。[Ars Nouveau](https://github.com/baileyholl/Ars-Nouveau) · [Iron's Spells 'n Spellbooks](https://github.com/iron431/Irons-Spells-n-Spellbooks)

来源仅用于机制与接口，未转载贴图、音效或源码。

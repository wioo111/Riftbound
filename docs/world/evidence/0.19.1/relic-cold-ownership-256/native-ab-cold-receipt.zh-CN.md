# #256 隔离专服：冷快照复现与修复

Minecraft Java 1.20.1 / Forge 47.3.0 / Java 17；同一完整基底，只替换 RelicEvents.class。真实离线嵌入协议玩家，不加载用户存档。私有观察器只用于布场、观察、保存，不进发布包。
- A 生产包 SHA d1955943804f2461ccd581ee76e70ba6b21b3ecf117b09254414c41569f514a0；B c20a49c05887f5691f0e7f9d0818ddf5f44c46cee04aa259e33acd7ce01fe3a9；实际记录使用观察器 SHA 2239b39c5b943b60ef8a8c2fee9556b698f20a84afcd128267ed501486675969。
- A/B 在线演员同坐标 (0.5,95,0.5) 携矿工遗灯，在真实屋顶、原生世界刻101，真实 Night Vision 219 ticks，放进原版 ActiveEffects，amplifier 0 / ambient yes / particles, icon no。
- A 在线 saveAll 冻结件 cc336a7f8718f681968b4a612a3485bdcdf7a62963323d23c1a1f1f7deacf1f8，无 ForgeData 归属。关闭 A 后独立 Forge 实例从此真实 playerdata 同一 UUID 冷登录，生效的夜视仍存在，最终新原版保存仍有原夜视。两次正常退出0。
- B 在线 saveAll 冻结件 4a5434624eee3a0463a9de6f0e6e7e591ebcc93ca3153ec66cde6d2d3e9d8b39，ForgeData riftstrataRelicVision=1。独立冷启动/真 PlayerList 登录，同 UUID 立即无夜视，marker 被消费，最终原版保存 ActiveEffects 为空。两次正常退出0且全部四维保存。
- 初次 A 在同刻临时布顶后用快速角色循环，夜视未触发，原始 HOLD 保留；第一次未制造/改写冷文件。有效两臂均改为等原生世界刻，随后按实际结果收集。
- 当前只完成遗灯冷泄漏原包/修复包比较。真实外部药水暖/冷对照与全12遗物行为仍后续执行，未算已验。
- 随后原生外部效果对照通过：真实 ServerPlayer.addEffect 给予普通可见夜视（不声称喝药动画），准确较短120刻，原版 icon 和 particles，marker=0；真实冷启保留相同外部效果与原始显示属性，正常四维保存退出。其原始暖/冷日志见 potion-control。当前修复仅所有权/冷登录，不改变遗物加成与资源；全套行为与光敏目标夹具仍独立继续。三份快照皆独立合成私有 QA 角色，非用户存档。

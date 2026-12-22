# #276 报晓鸡首

实际服务器睡眠登记主世界最近六张有效床，按两格物品的床头归一化，留存颜色、群系和附近过滤牌文。持鸡首潜行点另一床可选；普通右击完全交回原版。按钮带本人、一次性编号、超时、手持ItemStack身份、选定快捷格与当前逻辑服务端的来源床。战斗九秒、成功返程十秒内不可再用。

就近选目标两半正相邻可站格，避免跨越完全封住的墙；在即将跳转时重查床、维度、边界、活跃状态、原装物品、液体、危险方块和碰撞。失败不扣；成功的原版服务器跳转之后才扣一次。不修改睡眠人数、重生点与时间。远床最多同时四个，按床朝向算出两半和原地落脚实际涉及的至多四区块，读取这些区块邻域已生成的NBT；缺FULL记录则拒绝。核实后只为实际需要区块加0半径短票；超时、断线、死亡、跨维、维度卸载和结束释放。该路径不请求生成状态；常规玩家落地后客户端/专服的视距区块行为仍然沿用原版。休息、重登和死亡存档沿用Forge PlayerPersisted。

Integration调用 `RoosterReturn.register(bus)` 和 `RoosterReturn.setBloodSpawnCheck(BloodNight::isEventSpawn)`。后者只接受C实际临时mob标记，每玩家真实击杀最多1/40，掉落事件重复不重抽。屠户/鸡舍另引用 `riftstrata:rooster_head`。中英文合并 `tools/long_night_e_locales.json`（逐键），音效合并 `tools/long_night_e_sounds.json` 到原 sounds.json；`python tools/long_night_e_assets.py --sound` 生成原创像素物品与0.51秒合成鸡鸣（未使用外部素材）。去掉 --sound 只生成贴图/模型。

验证：Java17 及 Forge47.3.0 实际 mapped API 编译通过；以下仍须集成实机：同/异手，双用户旧token，近/远（区域必须此前确已生成），拆床、液体、完全封堵、维度切换、负例无消费、成功扣一次和冷却重进、持续读取超时。没有将静态检查当作真实床往返。

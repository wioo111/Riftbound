# #68 驿站图书馆：可选阅览角

驿站深处原有的图书馆分翼偶尔会多一座可翻阅的阅览角。沿原铜色中央过道走，在原讲台后有两段既有侧走道可绕到书架后的桌前；不用开门、拆墙、修机关或消耗材料。桌上的两页原版书说明现成的归路：走羊毛减弱脚步的振动，沿铜饰和嵌灯返回井梯，也可以绕开铁门。玩家可以直接略过，不改变主路或奖励；原讲台和档案补给桶都在原位置，没有额外战利品表、新物品、新界面或注册项。

新变体为 `riftbound:ancient/library_reading_nook`，与原图书馆同为 9×7×11，入口、整圈外壳、旧档案物资和中央过道不变。只将角落五个原空气格改成四块普通书架和一座原版讲台。原 `waystation`、`waystation_railway`、`library`、`tomb` 和 `lower_court` 模板未改，`start`、`works` 池与铁路文件未改。新世界的 `ancient/city` 池按库房/陵墓/下层王都/阅览角 2:3:3:1 加权，名义上的图书馆家族、陵墓和下层王都各占三分之一；原版 Jigsaw 仍会排除放不下的分翼。相同种子的新世界抽签可能不同；已生成区块和原有分翼资源不会替换。

## 复现和验证

只重建新分翼和城市池：`python tools/generate_ancient.py --reading-nook-only`。运行 `python tools/check_ancient_reading_nook.py` 和现有 `python tools/check_ancient.py`。四个旋转方向均验证两条 10 步往返、原档案桶和普通讲台仍可到达；闭合外壳及入口数据逐格等同于原图书馆。可读书按既有原版讲台和书的 NBT 序列化，可用时无需工具。

已有真实原图书馆记录：[948123 的自然生成回执](../../evidence/world-expansion/ancient-railway/three-seeds-58ef567.json)，存档起点区块 (-259,-54)，原附件包含 `riftbound:ancient/library`。本次没有重新启动该世界，也没有新分翼实机。之后从真实抽中这个分翼的新存档验证进出、实际翻页和重登、邻区块接缝与低亮度看清路标；不要用 /place 或打开了讲台就证明自然生成。

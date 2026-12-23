# 22f100b8 统一候选实际全量构建

Java17/Forge固定输入的完整重新编译、前向重映射、生产类/资源完整性及现有全量构建检查实际通过。628生产类、2181 ZIP成员，没有额外私有观察器；完整候选 SHA256 f77dca6f67d957d7c19041aa9b93053542ec7b6813b2ca32041a52e36b4425e9，7,357,901字节。此包包含血月主事件排他生产修复，不含任何受控RNG钩子。

与此前7504完整候选比较，仅 WorldEvents.class 和编译器合成 WorldEvents$1.class 改变。与证据中纯B生产候选59f666相比，WorldEvents.class 完全逐字相同；仅合成 switch helper 的行号表68→70不同（实际javap -p -c输出逐字相同，verbose差异保留，除文件路径/SHA以外仅LineNumberTable）。全部资源及其它类保持，三包CRC通过。尚需此完整包直接实际启动及后续未验收内容，不作为正式发布。

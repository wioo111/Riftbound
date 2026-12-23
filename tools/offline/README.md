# Riftstrata 受限资源的离线构建入口

负责在无网络、无 Gradle 缓存的机器上，用固定 ForgeGradle 已导出的 **Mojmap 编译 classpath + 官方 Renamer** 从指定 Git commit 构建完整候选。它不伪装成 `gradlew build`，不取代正式客户端/旧档验收，不写 Git、发行页或用户存档。当前实际验证平台 Linux、Python 3.11+、Java 17；既有仓库的 Python/Pillow/NumPy 等资源检查依赖仍需本机安装。

## 离线输入

由可信、已完成的 ForgeGradle 1.20.1 / Forge 47.3.0 / 官方映射和 GeckoLib 4.8.6 环境导出的原始输入文件（不把二进制依赖重新提交到仓库）：

```
<bundle>/compile/raw/manifest.json
<bundle>/compile/raw/lib/0001/....jar
... # 114 个，逐个 manifest 中准确位置
<bundle>/compile/tools/manifest.json
<bundle>/compile/tools/renamer-2.0.4-all.jar
<bundle>/compile/tools/mappings.tsrg
<jdk17>/bin/java
<jdk17>/bin/javac
<jdk17>/bin/javap
```

该 profile 固定的受审清单 SHA256：classpath `3da3c68a1641ec1d4d1a09b982ff67105d0c527f65d8977180703189ad7d5e79`、Renamer `30eaf6590407a54457f687a8cefc8271eb8029b5039c4c5f1cc169892ecf3043`。每个 114 JAR 的长度/散列、Renamer和映射文件也逐一验证，并核对原导出命令的继承库顺序；任一错误立即拒绝。Renamer 2.0.4 SHA `86a5c5d35b87e19c3ea99ffdc6d8e12b2bca3067a646a40a9fd91b6dc0d9376c`，正向 Mojmap→SRG映射 SHA `bedbe39c5d32a2b2f59889b25eab290db3b0f5c82cdc3ece9ba24a28dfb16c15`。不同技术栈须明确建立新受审profile，不能临时改校验。

`--dependency` 接受原版发布的 GeckoLib 4.8.6 Forge JAR（SHA `6a7b96faf47ff6f925a0934795a3a61fca098fb82881f5be5b48bb6e18ab4019`），或从本仓既有正式 complete.jar 提取这个经散列验证的内嵌依赖，仅用该依赖，不从旧 release 继承任何生产类、资源、版本号或清单。

调用示例，在仓库根执行：

```bash
python -B tools/offline/build_offline.py \
  --repo . --revision HEAD --bundle /path/to/pinned-bundle \
  --jdk /path/to/jdk17 --dependency artifacts/riftstrata-0.19.1-complete.jar \
  --out /path/to/new-empty-output-directory
```

输出目录必须不存在；脚本自行建立，不覆盖历史JAR。固定版本从指定 commit 的 `gradle.properties` 注入，版本冻结/提升应先在正式源分支完成之后以该commit构建。工具读取 Git archive 中实际已提交的 `src/main/java` 和资源（包括存在时的 `src/generated/resources`）、工具及许可证；不会混入并行工作树的未提交内容。JDK 版本写入回执，严格的跨机器字节级编译复现需要相同 JDK 发行版/补丁版，不能仅用 Java 主版本来宣称相同编译结果。

## 默认完整验证

实际构建不需要启动 Gradle daemon，单 CPU `javac` maximum heap 550MiB，单 CPU Renamer maximum heap 420MiB，Linux启动编译或Remap前要求至少2GiB MemAvailable。使用 Java17 `--release 17`、UTF-8、无注解处理器的生产类根；继承库以精确顺序映射 `--disable-abstract-param`。禁止反向映射、禁止测试类/源模型、禁止重复/大小写冲突资源。按**现行**源码枚举全部资源，新增不会遗漏，删除不会残留；生成资源与主资源同名即拒绝而非静默覆盖。原版 `mods.toml`/`pack.mcmeta` 全部 `${...}` 变量完成替换。输出归档采用确定的时间和文件顺序。真实运行符号哨兵检查 GeckoLib 客户端继承桥接与世界生成 BlockPos 访问，避免出现能编译但运行命名空间相反的坏包。

正式离线 build 模式强制执行当前 `tools/verify_bosses.py verify_build()` 的全部现行静态验收项目，完全对应：

1. `tools/check_production_inputs.py <classes> <thin.jar>`
2. `tools/check.py <thin.jar>`（隔离源码副本允许资源确定性再生）
3. `tools/check_progression.py <thin.jar>`
4. `tools/check_wayfarer_journal.py <thin.jar>`
5. `tools/check_deer.py`
6. `tools/check_moon.py <thin.jar>`

即**生产输入门槛加原入口后续五项检查**，任一失败不能产出complete候选。通过后调用仓库现有 `tools/package_riftstrata_single.py`，保持 GeckoLib、McLib、许可及生产归档字节完整性，不取消已有打包校验。结果包含 `thin.jar`，唯一玩家候选 `riftstrata-<version>-candidate-complete.jar`、每项日志、源输入清单和 `receipt.json`（commit/输入散列/类数/包散列/大小/Java版本）。在真实干净 Forge 实例完成规定验收后，才可由总控发布为正式唯一完整 JAR。

## 已构建产物的独立包装审计（不重新编译、不算新构建）

同时明确传入四个审计参数：`--audit-classes <原编译类目录>`、`--audit-remapped <原Remap.jar>`、`--audit-remapped-sha <受审Remap散列>`、`--audit-source-revision <原编译 commit>`，并使用相同 `--revision`。此模式不能证明当前运行完成了编译；默认只做生产类/资源/打包、安全映射哨兵，`--full-checks` 可额外执行上述全部静态门槛。

本次实际已用既有 commit `3dac61771a261a74c2749bf1716564fe3ff0b9b0e23693c5130606a25195399f` 的独立已构建615类快照，重复两次审计构建；2152个外层文件的成员数据均与正确既有快照逐字相同，0遗漏、0陈旧文件，两份完整候选SHA完全相同 `62ba3c2cfe7d0735595fde36acb7ec9d7067005e39e81cda130c4ee50bd7e340`（ZIP时间/次序规范化后文件整体SHA不同于此前快照属预期），48条原版合成形状通过。另以一个独立小型 Java 类实际走 `javac`+Renamer正向映射，真实 `BlockPos.getX()`转为SRG `BlockPos.m_123341_()`；已知旧反向重映射坏产物被实际拒绝。资源新增、删除、generated、版本注入、重名/大小写/伪装Class/未定义模板测试通过。尚未由此入口独立重编全部615类（避免重复主控已完成的大规模构建）；最终整合版本应使用实际构建模式记录真实全量新编译及运行证据。

## 原 Gradle Wrapper

现存 `gradlew` 8.8 distribution固定散列，正常环境继续使用正式 wrapper。无缓存环境即使加 `--offline`，wrapper尚未安装的distribution以及ForgeGradle/Gradle插件缓存仍缺失；Mapped JAR export也不能充当完整Gradle缓存。已有正确缓存时可执行：

```bash
./gradlew --offline --no-daemon --max-workers=1 -Dorg.gradle.jvmargs='-Xmx1g -Dfile.encoding=UTF-8' build
```

仓库 `libs` 为空时应提前准备同版本受审 GeckoLib开发依赖。禁止将外部未经核验的Gradle插件、镜像或错误依赖当作原正式编译。本入口不下载依赖、不请求外部凭证、不改变技术栈。

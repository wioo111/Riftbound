# 原历史证据冻结复验

当前主线验证入口：`python -B tools/verify_bosses.py history --archive-root <独立原始checkout>`（运行时从当前qa-repo调用）。精确原始 Git commit `9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088`，原runner blob `cefb86a1f97cb8a56617e78498137353bf253e977cff8437d39fddfae29b1f7e`。

原对象保存在本地 `archive/pre-cleanup-20261223` 历史对象库中，无需修改主线。复验时构建了独立SHA256 Git 仓，通过只读Git alternates引用既有原对象，再 `git checkout --detach` 到精确冻结commit；无伪造数据、无回写生产树、无历史源改动。历史 checkout 运行前后 `git status --porcelain=v1 --untracked-files=all --ignored=matching` 均为空。原生验证入口检查原commit、runner blob、路径和clean状态后才调用原脚本。两次历史执行日志SHA一致，第二次直接重定向而非管道，实际exit0。完整原始stdout见 `history.log`。

历史runner规定范围为0.2.0、0.3.0、0.3.1 Guardian；0.3.0 Ray；0.3.1 Wave；0.4.0-dev追逐；0.4.0 Eye；0.5.0 Eater；0.6.0-dev/0.6.0 Deerclops。该证据复核原历史文件和当时记录的断言，不能替代新版本构建、当前实机或其他历史版本的测试。
